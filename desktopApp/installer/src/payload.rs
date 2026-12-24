use std::fs::{self, File};
use std::io::{self, BufReader, BufWriter, Read, Seek, SeekFrom, Write};
use std::path::{Path, PathBuf};
use std::time::{Duration, UNIX_EPOCH};

use sha2::{Digest, Sha256};

use crate::Failure;

pub struct Payload {
	file: File,
	pub stub: u64,
	pub packed: u64,
	pub unpacked: u64,
	pub version: String,
	hash: [u8; 32],
}

pub fn safe_path(name: &str) -> Option<PathBuf> {
	let mut path = PathBuf::new();

	for part in name.split('/') {
		let stem = part.split('.').next().unwrap_or_default().trim_end().to_ascii_uppercase();
		let is_device = matches!(stem.as_str(), "CON" | "PRN" | "AUX" | "NUL" | "CONIN$" | "CONOUT$")
			|| ((stem.starts_with("COM") || stem.starts_with("LPT")) && stem.chars().count() == 4 && stem.ends_with(char::is_numeric));
		let has_forbidden = part.contains(|c: char| c.is_control() || "\\:*?\"<>|".contains(c));

		if part.is_empty() || part.ends_with(['.', ' ']) || has_forbidden || is_device {
			return None;
		}

		path.push(part);
	}

	Some(path)
}

pub fn pack(stub: Option<&Path>, app: &Path, version: &str, output: &Path) -> Result<u64, String> {
	let layouts: [&[&str]; 3] = [
		&["Sahur.exe", "app/sahur.jsa", "runtime"],
		&["bin/Sahur", "bin/sahur-launcher", "lib/app/sahur.jsa", "lib/runtime"],
		&["Contents/MacOS/Sahur", "Contents/MacOS/sahur-launcher", "Contents/Info.plist", "Contents/runtime"],
	];
	let layout = layouts.iter().find(|layout| app.join(layout[0]).exists()).ok_or_else(|| format!("{} holds no app", app.display()))?;

	if let Some(needed) = layout.iter().find(|needed| !app.join(needed).exists()) {
		return Err(format!("{} has no {needed}", app.display()));
	}

	if version.is_empty() || version.len() > 64 {
		return Err("the version must have 1 to 64 characters".to_string());
	}

	let mut names = Vec::new();
	let mut folders = vec![String::new()];

	while let Some(folder) = folders.pop() {
		for entry in fs::read_dir(app.join(&folder)).map_err(|e| format!("cannot list {folder}: {e}"))? {
			let entry = entry.map_err(|e| format!("cannot list {folder}: {e}"))?;
			let name = entry.file_name().into_string().map_err(|name| format!("{name:?} is not a valid name"))?;

			if folder.is_empty() && matches!(name.as_str(), "portable" | "data" | "cache") {
				continue;
			}

			let name = if folder.is_empty() { name } else { format!("{folder}/{name}") };

			if safe_path(&name).is_none() {
				return Err(format!("{name} is not a name Windows can hold"));
			}

			let kind = entry.file_type().map_err(|e| format!("cannot read {name}: {e}"))?;
			let is_file_link = kind.is_symlink() && stub.is_none() && entry.path().is_file();

			if kind.is_dir() {
				folders.push(name);
			} else if kind.is_file() || is_file_link {
				names.push(name);
			} else {
				return Err(format!("{name} is a link, and the installer only holds files"));
			}
		}
	}

	names.sort();

	let write = || -> io::Result<u64> {
		let mut out = File::options().read(true).write(true).create(true).truncate(true).open(output)?;
		let start = stub.map_or(Ok(0), |stub| io::copy(&mut File::open(stub)?, &mut out))?;

		let mut encoder = zstd::Encoder::new(BufWriter::new(&mut out), 19)?;
		encoder.multithread(std::thread::available_parallelism().map_or(1, |count| count.get() as u32))?;
		encoder.long_distance_matching(true)?;
		encoder.window_log(27)?;

		let mut archive = tar::Builder::new(encoder);
		let mut unpacked = 0;

		for name in &names {
			let file = File::open(app.join(name))?;
			let metadata = file.metadata()?;
			let modified = metadata.modified()?.duration_since(UNIX_EPOCH).unwrap_or_default().as_secs();

			let mut header = tar::Header::new_gnu();
			header.set_size(metadata.len());
			header.set_mtime(modified);
			header.set_mode(0o644);

			#[cfg(unix)]
			if std::os::unix::fs::PermissionsExt::mode(&metadata.permissions()) & 0o111 != 0 {
				header.set_mode(0o755);
			}

			archive.append_data(&mut header, name, file)?;
			unpacked += metadata.len();
		}

		archive.into_inner()?.finish()?.flush()?;

		let packed = out.stream_position()? - start;
		out.write_all(version.as_bytes())?;
		out.write_all(&(version.len() as u64).to_le_bytes())?;
		out.write_all(&packed.to_le_bytes())?;
		out.write_all(&unpacked.to_le_bytes())?;

		out.seek(SeekFrom::Start(start))?;
		let mut hasher = Sha256::new();
		io::copy(&mut out, &mut hasher)?;
		out.write_all(&hasher.finalize())?;
		out.write_all(b"SAHURPK1")?;
		out.sync_all()?;

		Ok(packed)
	};

	write().map_err(|e| format!("cannot write {}: {e}", output.display()))
}

impl Payload {
	pub fn open(exe: &Path) -> io::Result<Option<Payload>> {
		let mut file = File::open(exe)?;
		let length = file.metadata()?.len();

		if length < 64 {
			return Ok(None);
		}

		let mut trailer = [0u8; 64];
		file.seek(SeekFrom::End(-64))?;
		file.read_exact(&mut trailer)?;

		if &trailer[56..] != b"SAHURPK1" {
			return Ok(None);
		}

		let number = |at: usize| u64::from_le_bytes(trailer[at..at + 8].try_into().unwrap());
		let (version_length, packed, unpacked) = (number(0), number(8), number(16));
		let stub = (length - 64).checked_sub(version_length).and_then(|rest| rest.checked_sub(packed));

		let Some(stub) = stub.filter(|_| version_length <= 64) else {
			return Err(io::Error::new(io::ErrorKind::InvalidData, "the installer is incomplete"));
		};

		let mut version = vec![0u8; version_length as usize];
		file.seek(SeekFrom::Start(stub + packed))?;
		file.read_exact(&mut version)?;

		Ok(Some(Payload {
			file,
			stub,
			packed,
			unpacked,
			version: String::from_utf8_lossy(&version).into_owned(),
			hash: trailer[24..56].try_into().unwrap(),
		}))
	}

	pub fn verify(&mut self, step: &mut dyn FnMut(u64) -> bool) -> Result<(), Failure> {
		self.file.seek(SeekFrom::Start(self.stub)).map_err(|e| format!("The installer cannot be read: {e}"))?;

		let total = self.packed + self.version.len() as u64 + 24;
		let mut source = (&self.file).take(total);
		let mut buffer = vec![0u8; 1 << 20];
		let mut hasher = Sha256::new();
		let mut done = 0;

		loop {
			let count = source.read(&mut buffer).map_err(|e| format!("The installer cannot be read: {e}"))?;

			if count == 0 {
				break;
			}

			hasher.update(&buffer[..count]);
			done += count as u64;

			if !step(done) {
				return Err(Failure::Cancelled);
			}
		}

		if done != total || hasher.finalize().as_slice() != self.hash {
			return Err(Failure::Message("This installer is damaged. Download it again.".to_string()));
		}

		Ok(())
	}

	pub fn copy_stub(&mut self, to: &Path) -> io::Result<()> {
		self.file.seek(SeekFrom::Start(0))?;
		io::copy(&mut (&self.file).take(self.stub), &mut File::create_new(to)?)?;

		Ok(())
	}

	pub fn unpack(&mut self, into: &Path, step: &mut dyn FnMut(u64) -> bool) -> Result<Vec<String>, Failure> {
		let damaged = |e: io::Error| format!("The installer cannot be read: {e}");
		self.file.seek(SeekFrom::Start(self.stub)).map_err(damaged)?;

		let source = BufReader::with_capacity(1 << 20, (&self.file).take(self.packed));
		let mut archive = tar::Archive::new(zstd::Decoder::with_buffer(source).map_err(damaged)?);
		let mut buffer = vec![0u8; 1 << 18];
		let mut names = Vec::new();
		let mut done = 0;

		for entry in archive.entries().map_err(damaged)? {
			let mut entry = entry.map_err(damaged)?;
			let name = String::from_utf8(entry.path_bytes().into_owned()).unwrap_or_default();

			let Some(path) = safe_path(&name).filter(|_| entry.header().entry_type().is_file()) else {
				return Err(Failure::Message("This installer holds a file it should not. Download it again.".to_string()));
			};

			let path = into.join(path);
			let modified = UNIX_EPOCH + Duration::from_secs(entry.header().mtime().map_err(damaged)?);
			let failed = |e: io::Error| format!("Cannot write {}: {e}", path.display());

			if let Some(parent) = path.parent() {
				fs::create_dir_all(parent).map_err(failed)?;
			}

			let mut file = File::create_new(&path).map_err(failed)?;

			loop {
				let count = entry.read(&mut buffer).map_err(damaged)?;

				if count == 0 {
					break;
				}

				file.write_all(&buffer[..count]).map_err(failed)?;
				done += count as u64;

				if !step(done) {
					return Err(Failure::Cancelled);
				}
			}

			file.set_modified(modified).map_err(failed)?;

			#[cfg(unix)]
			if entry.header().mode().unwrap_or(0) & 0o111 != 0 {
				file.set_permissions(std::os::unix::fs::PermissionsExt::from_mode(0o755)).map_err(failed)?;
			}

			names.push(name);
		}

		if done != self.unpacked {
			return Err(Failure::Message("This installer is damaged. Download it again.".to_string()));
		}

		Ok(names)
	}
}

#[cfg(test)]
mod tests {
	use super::*;

	fn scene(name: &str) -> PathBuf {
		let root = std::env::temp_dir().join(format!("sahur-payload-{}-{name}", std::process::id()));
		let _ = fs::remove_dir_all(&root);

		for (file, seconds) in [("Sahur.exe", 1_700_000_001), ("app/sahur.jsa", 1_700_000_003), ("app/Sahur-a.jar", 1_600_000_007), ("runtime/lib/modules", 1_500_000_009), ("portable", 1), ("data/settings", 1)] {
			let path = root.join("app").join(file);
			fs::create_dir_all(path.parent().unwrap()).unwrap();
			fs::write(&path, file.repeat(1000)).unwrap();
			File::options().write(true).open(&path).unwrap().set_modified(UNIX_EPOCH + Duration::new(seconds, 900_000_000)).unwrap();
		}

		fs::write(root.join("stub.exe"), "stub".repeat(50)).unwrap();
		root
	}

	#[test]
	fn holds_only_safe_names() {
		for name in ["Sahur.exe", "app/Sahur-1.0.jar", "runtime/bin/server/jvm.dll", "Сахур.lnk", "app/.jpackage.xml", "common/COMB"] {
			assert!(safe_path(name).is_some(), "{name}");
		}

		for name in ["", "/etc/passwd", "../a", "a/../../b", "a/./b", "a//b", "a/", "C:/a", "C:a", "a\\..\\b", "\\\\server\\a", "a:stream", "NUL", "app/com1.txt", "a/b.", "a ", "a\nb"] {
			assert!(safe_path(name).is_none(), "{name}");
		}
	}

	#[test]
	fn unpacks_what_it_packed() {
		let root = scene("round");
		let setup = root.join("setup.exe");
		pack(Some(&root.join("stub.exe")), &root.join("app"), "5.8.3b", &setup).unwrap();

		assert!(Payload::open(&root.join("stub.exe")).unwrap().is_none());

		let mut payload = Payload::open(&setup).unwrap().unwrap();
		assert_eq!(payload.version, "5.8.3b");
		assert_eq!(payload.stub, 200);

		let into = root.join("into");
		let mut last = 0;
		payload.verify(&mut |_| true).unwrap();
		let names = payload
			.unpack(&into, &mut |done| {
				last = done;
				true
			})
			.unwrap();

		assert_eq!(names, ["Sahur.exe", "app/Sahur-a.jar", "app/sahur.jsa", "runtime/lib/modules"]);
		assert_eq!(last, payload.unpacked);

		for name in &names {
			let (before, after) = (root.join("app").join(name), into.join(name));
			let seconds = |path: &Path| fs::metadata(path).unwrap().modified().unwrap().duration_since(UNIX_EPOCH).unwrap().as_secs();
			assert_eq!(fs::read(&before).unwrap(), fs::read(&after).unwrap());
			assert_eq!(seconds(&before), seconds(&after));
		}

		payload.copy_stub(&root.join("uninstall.exe")).unwrap();
		assert_eq!(fs::read(root.join("stub.exe")).unwrap(), fs::read(root.join("uninstall.exe")).unwrap());

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn notices_damage_and_cancels() {
		let root = scene("damage");
		let setup = root.join("setup.exe");
		pack(Some(&root.join("stub.exe")), &root.join("app"), "5.8.3", &setup).unwrap();

		let mut payload = Payload::open(&setup).unwrap().unwrap();
		assert_eq!(payload.verify(&mut |_| false), Err(Failure::Cancelled));
		assert_eq!(payload.unpack(&root.join("cancelled"), &mut |_| false), Err(Failure::Cancelled));

		let bytes = fs::read(&setup).unwrap();

		for at in [payload.stub as usize + 20, bytes.len() - 70, bytes.len() - 45] {
			let mut damaged = bytes.clone();
			damaged[at] ^= 1;
			fs::write(&setup, damaged).unwrap();
			let verified = Payload::open(&setup).map(|payload| payload.unwrap().verify(&mut |_| true));
			assert!(!matches!(verified, Ok(Ok(()))));
		}

		fs::write(&setup, &bytes[230..]).unwrap();
		assert!(Payload::open(&setup).is_err());

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn refuses_an_entry_that_climbs_out() {
		let root = scene("climb");
		let setup = root.join("setup.exe");

		for (name, kind) in [("../escaped.txt", tar::EntryType::Regular), ("link", tar::EntryType::Symlink)] {
			let mut header = tar::Header::new_gnu();
			header.set_size(0);
			header.set_entry_type(kind);
			header.as_old_mut().name[..name.len()].copy_from_slice(name.as_bytes());
			header.set_cksum();

			let mut archive = tar::Builder::new(zstd::Encoder::new(Vec::new(), 1).unwrap());
			archive.append(&header, io::empty()).unwrap();
			let packed = archive.into_inner().unwrap().finish().unwrap();
			fs::write(&setup, &packed).unwrap();

			let mut payload = Payload { file: File::open(&setup).unwrap(), stub: 0, packed: packed.len() as u64, unpacked: 0, version: String::new(), hash: [0; 32] };
			assert!(matches!(payload.unpack(&root.join("into"), &mut |_| true), Err(Failure::Message(_))));
			assert!(!root.join("escaped.txt").exists());
		}

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn needs_the_class_archive() {
		let root = scene("archive");
		fs::remove_file(root.join("app/app/sahur.jsa")).unwrap();
		assert!(pack(Some(&root.join("stub.exe")), &root.join("app"), "5.8.3", &root.join("setup.exe")).unwrap_err().contains("sahur.jsa"));
		fs::remove_dir_all(root).unwrap();
	}

	#[cfg(unix)]
	#[test]
	fn keeps_programs_runnable_without_a_stub() {
		use std::os::unix::fs::PermissionsExt;

		let root = scene("runnable");
		let app = root.join("linux");

		for (file, mode) in [("bin/Sahur", 0o755), ("bin/sahur-launcher", 0o755), ("lib/app/sahur.jsa", 0o644), ("lib/runtime/release", 0o644)] {
			fs::create_dir_all(app.join(file).parent().unwrap()).unwrap();
			fs::write(app.join(file), file).unwrap();
			fs::set_permissions(app.join(file), PermissionsExt::from_mode(mode)).unwrap();
		}

		std::os::unix::fs::symlink("release", app.join("lib/runtime/link")).unwrap();
		pack(None, &app, "6.4.0", &root.join("app.pack")).unwrap();

		let mut payload = Payload::open(&root.join("app.pack")).unwrap().unwrap();
		let into = root.join("placed");
		payload.verify(&mut |_| true).unwrap();
		payload.unpack(&into, &mut |_| true).unwrap();

		assert_eq!(payload.stub, 0);
		assert_eq!(fs::metadata(into.join("bin/Sahur")).unwrap().permissions().mode() & 0o777, 0o755);
		assert_eq!(fs::metadata(into.join("lib/app/sahur.jsa")).unwrap().permissions().mode() & 0o111, 0);
		assert_eq!(fs::read_to_string(into.join("lib/runtime/link")).unwrap(), "lib/runtime/release");
	}
}
