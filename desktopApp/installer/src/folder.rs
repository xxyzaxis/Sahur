use std::collections::BTreeSet;
use std::fs;
use std::io;
use std::path::{Path, PathBuf};
use std::time::Duration;

use serde::{Deserialize, Serialize};

use crate::payload::{safe_path, Payload};
use crate::Failure;

#[derive(Debug, Default, Serialize, Deserialize)]
pub struct Manifest {
	pub version: String,
	pub files: Vec<String>,
}

pub fn manifest(folder: &Path) -> Option<Manifest> {
	serde_json::from_slice(&fs::read(folder.join("sahur-install.json")).ok()?).ok()
}

pub fn choose(chosen: &Path) -> Result<PathBuf, String> {
	for folder in [chosen.to_path_buf(), chosen.join(if cfg!(target_os = "macos") { "Sahur.app" } else { "Sahur" })] {
		if folder.parent().is_none() {
			continue;
		}

		match fs::read_dir(&folder) {
			Err(e) if e.kind() == io::ErrorKind::NotFound => return Ok(folder),
			Err(e) => return Err(format!("{} cannot be used: {e}", folder.display())),
			Ok(mut entries) => {
				if entries.next().is_none() || manifest(&folder).is_some() {
					return Ok(folder);
				}
			}
		}
	}

	Err(format!("{} already holds other files. Choose another folder.", chosen.display()))
}

fn move_folder(from: &Path, to: &Path) -> io::Result<()> {
	for _ in 0..40 {
		match fs::rename(from, to) {
			Err(e) if e.kind() == io::ErrorKind::PermissionDenied || e.raw_os_error() == Some(32) => std::thread::sleep(Duration::from_millis(250)),
			other => return other,
		}
	}

	fs::rename(from, to)
}

fn discard(previous: &Path, target: &Path) {
	if remove(previous, &mut |_| {}).is_err() {
		return;
	}

	let mut folders = vec![previous.to_path_buf()];
	let mut at = 0;

	while at < folders.len() {
		for entry in fs::read_dir(&folders[at]).into_iter().flatten().flatten() {
			let path = entry.path();

			if entry.file_type().is_ok_and(|kind| kind.is_dir()) {
				folders.push(path);
				continue;
			}

			let kept = target.join(path.strip_prefix(previous).unwrap_or(&path));

			if !kept.exists() {
				let _ = kept.parent().map(fs::create_dir_all);
				let _ = fs::rename(&path, &kept);
			}
		}

		at += 1;
	}

	for folder in folders.iter().rev() {
		let _ = fs::remove_dir(folder);
	}
}

pub fn install(
	payload: &mut Payload,
	target: &Path,
	progress: &mut dyn FnMut(&str, f64) -> bool,
	close: &mut dyn FnMut(&Path) -> Result<(), String>,
	register: &mut dyn FnMut(&Path) -> Result<(), String>,
) -> Result<(), Failure> {
	let (Some(parent), Some(name)) = (target.parent(), target.file_name()) else {
		return Err(Failure::Message(format!("{} cannot be used. Choose another folder.", target.display())));
	};

	fs::create_dir_all(parent).map_err(|e| format!("{} cannot be created: {e}", parent.display()))?;

	let beside = |ending: &str| {
		(1..)
			.map(|number| if number == 1 { ending.to_string() } else { format!("{ending}-{number}") })
			.map(|ending| parent.join(format!("{}.{ending}", name.to_string_lossy())))
			.find(|folder| !folder.exists() || manifest(folder).is_some())
			.unwrap()
	};
	let (staging, previous) = (beside("installing"), beside("previous"));

	if manifest(&previous).is_some() {
		if manifest(target).is_some() {
			discard(&previous, target);
		} else {
			let _ = fs::remove_dir(target);
			move_folder(&previous, target).map_err(|e| format!("The last version cannot be restored: {e}"))?;
		}
	}

	let previous = if previous.exists() { parent.join(format!("{}.previous-{}", name.to_string_lossy(), std::process::id())) } else { previous };

	if staging.exists() {
		fs::remove_dir_all(&staging).map_err(|e| format!("{} cannot be cleaned up: {e}", staging.display()))?;
	}

	let write_manifest = |manifest: &Manifest| {
		let text = serde_json::to_vec_pretty(manifest).map_err(io::Error::from)?;
		fs::write(staging.join("sahur-install.json"), text)
	};

	let mut prepare = || -> Result<(), Failure> {
		let cannot_write = |e: io::Error| format!("{} cannot be written to: {e}", parent.display());
		fs::create_dir(&staging).map_err(cannot_write)?;
		write_manifest(&Manifest::default()).map_err(cannot_write)?;

		let (packed, unpacked) = (payload.packed.max(1) as f64, payload.unpacked.max(1) as f64);
		payload.verify(&mut |done| progress("Checking the download", done as f64 / packed * 8.0))?;

		let mut files = payload.unpack(&staging, &mut |done| progress("Copying the app", 8.0 + done as f64 / unpacked * 86.0))?;

		if payload.stub > 0 {
			payload.copy_stub(&staging.join("uninstall.exe")).map_err(cannot_write)?;
			files.push("uninstall.exe".to_string());
		}

		write_manifest(&Manifest { version: payload.version.clone(), files }).map_err(cannot_write)?;

		if !progress("Putting it in place", 95.0) {
			return Err(Failure::Cancelled);
		}

		if target.exists() {
			close(target)?;
		}

		Ok(())
	};

	if let Err(failure) = prepare() {
		let _ = fs::remove_dir_all(&staging);
		return Err(failure);
	}

	let has_previous = manifest(target).is_some();

	if has_previous {
		if let Err(e) = move_folder(target, &previous) {
			let _ = fs::remove_dir_all(&staging);
			return Err(Failure::Message(format!("{} is in use: {e} Close Сахур and try again.", target.display())));
		}
	} else {
		let _ = fs::remove_dir(target);
	}

	let placed = move_folder(&staging, target).map_err(|e| format!("{} cannot be created: {e}", target.display())).and_then(|()| {
		progress("Finishing", 97.0);
		register(target)
	});

	if let Err(message) = placed {
		if target.exists() {
			let _ = move_folder(target, &staging);
		}

		if has_previous {
			let _ = move_folder(&previous, target);
		}

		let _ = fs::remove_dir_all(&staging);
		return Err(Failure::Message(message));
	}

	if has_previous {
		discard(&previous, target);
	}

	progress("Finishing", 100.0);

	Ok(())
}

pub fn remove(folder: &Path, progress: &mut dyn FnMut(f64)) -> Result<(), String> {
	let Some(manifest) = manifest(folder) else {
		return Err(format!("{} was not installed by this installer, so nothing was removed.", folder.display()));
	};

	let mut parents = BTreeSet::new();
	let mut stuck = None;

	for (index, path) in manifest.files.iter().filter_map(|name| safe_path(name)).enumerate() {
		let file = folder.join(&path);

		for attempt in 0.. {
			match fs::remove_file(&file) {
				Err(e) if e.kind() != io::ErrorKind::NotFound && stuck.is_none() && attempt < 20 => std::thread::sleep(Duration::from_millis(150)),
				Err(e) if e.kind() != io::ErrorKind::NotFound => {
					stuck = Some(format!("{} cannot be removed: {e}", file.display()));
					break;
				}
				_ => break,
			}
		}

		parents.extend(path.ancestors().skip(1).filter(|parent| !parent.as_os_str().is_empty()).map(Path::to_path_buf));
		progress((index + 1) as f64 / manifest.files.len() as f64 * 100.0);
	}

	for parent in parents.iter().rev() {
		let _ = fs::remove_dir(folder.join(parent));
	}

	if let Some(message) = stuck {
		return Err(message);
	}

	fs::remove_file(folder.join("sahur-install.json")).map_err(|e| format!("{} cannot be removed: {e}", folder.display()))?;
	let _ = fs::remove_dir(folder);

	Ok(())
}

#[cfg(test)]
mod tests {
	use super::*;
	use crate::payload::pack;

	fn scene(name: &str, version: &str, extra: &str) -> (PathBuf, Payload) {
		let root = std::env::temp_dir().join(format!("sahur-folder-{}-{name}", std::process::id()));
		let app = root.join(format!("image-{version}"));

		for file in ["Sahur.exe", "app/sahur.jsa", "runtime/lib/modules", extra] {
			fs::create_dir_all(app.join(file).parent().unwrap()).unwrap();
			fs::write(app.join(file), version).unwrap();
		}

		let setup = root.join(format!("setup-{version}.exe"));
		fs::write(root.join("stub.exe"), "stub").unwrap();
		pack(Some(&root.join("stub.exe")), &app, version, &setup).unwrap();

		(root, Payload::open(&setup).unwrap().unwrap())
	}

	fn place(payload: &mut Payload, target: &Path) -> Result<(), Failure> {
		install(payload, target, &mut |_, _| true, &mut |_| Ok(()), &mut |_| Ok(()))
	}

	#[test]
	fn installs_only_where_it_may() {
		let root = std::env::temp_dir().join(format!("sahur-choose-{}", std::process::id()));
		let app = if cfg!(target_os = "macos") { "Sahur.app" } else { "Sahur" };
		fs::create_dir_all(root.join("empty")).unwrap();
		fs::create_dir_all(root.join("music")).unwrap();
		fs::write(root.join("music/song.flac"), "").unwrap();

		assert_eq!(choose(&root.join("new")).unwrap(), root.join("new"));
		assert_eq!(choose(&root.join("empty")).unwrap(), root.join("empty"));
		assert_eq!(choose(&root.join("music")).unwrap(), root.join("music").join(app));
		assert_eq!(choose(Path::new("/")).unwrap(), Path::new("/").join(app));
		assert!(choose(&root.join("music/song.flac")).is_err());

		fs::create_dir_all(root.join("music").join(app)).unwrap();
		fs::write(root.join("music").join(app).join("sun.flac"), "").unwrap();
		assert!(choose(&root.join("music")).is_err());

		fs::write(root.join("music").join(app).join("sahur-install.json"), r#"{"version":"1","files":[]}"#).unwrap();
		assert_eq!(choose(&root.join("music")).unwrap(), root.join("music").join(app));

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn updates_and_removes_only_its_own_files() {
		let (root, mut first) = scene("update", "1.0.0", "app/old/old.jar");
		let (_, mut second) = scene("update", "2.0.0", "app/new.jar");
		let target = root.join("Programs/Sahur");

		place(&mut first, &target).unwrap();
		assert_eq!(fs::read_to_string(target.join("Sahur.exe")).unwrap(), "1.0.0");
		assert_eq!(fs::read_to_string(target.join("uninstall.exe")).unwrap(), "stub");

		fs::write(target.join("app/mine.txt"), "mine").unwrap();
		place(&mut second, &target).unwrap();

		assert_eq!(manifest(&target).unwrap().version, "2.0.0");
		assert_eq!(fs::read_to_string(target.join("Sahur.exe")).unwrap(), "2.0.0");
		assert_eq!(fs::read_to_string(target.join("app/mine.txt")).unwrap(), "mine");
		assert!(!target.join("app/old").exists());
		assert_eq!(fs::read_dir(root.join("Programs")).unwrap().count(), 1);

		remove(&target, &mut |_| {}).unwrap();
		assert!(target.join("app/mine.txt").exists());
		assert!(!target.join("Sahur.exe").exists() && !target.join("runtime").exists());
		assert!(remove(&target, &mut |_| {}).is_err());

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn keeps_the_last_version_when_it_fails() {
		let (root, mut first) = scene("restore", "1.0.0", "app/a.jar");
		let (_, mut second) = scene("restore", "2.0.0", "app/b.jar");
		let target = root.join("Programs/Sahur");
		place(&mut first, &target).unwrap();

		let refused = install(&mut second, &target, &mut |_, _| true, &mut |_| Ok(()), &mut |_| Err("no".to_string()));
		assert_eq!(refused, Err(Failure::Message("no".to_string())));

		let busy = install(&mut second, &target, &mut |_, _| true, &mut |_| Err("busy".to_string()), &mut |_| Ok(()));
		assert_eq!(busy, Err(Failure::Message("busy".to_string())));

		let cancelled = install(&mut second, &target, &mut |_, percent| percent < 50.0, &mut |_| Ok(()), &mut |_| Ok(()));
		assert_eq!(cancelled, Err(Failure::Cancelled));

		assert_eq!(manifest(&target).unwrap().version, "1.0.0");
		assert_eq!(fs::read_to_string(target.join("app/a.jar")).unwrap(), "1.0.0");
		assert_eq!(fs::read_dir(root.join("Programs")).unwrap().count(), 1);

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn recovers_from_a_stop_in_the_middle() {
		let (root, mut first) = scene("recover", "1.0.0", "app/a.jar");
		let (_, mut second) = scene("recover", "2.0.0", "app/b.jar");
		let target = root.join("Programs/Sahur");
		place(&mut first, &target).unwrap();

		fs::rename(&target, root.join("Programs/Sahur.previous")).unwrap();
		fs::create_dir(root.join("Programs/Sahur.installing")).unwrap();
		fs::write(root.join("Programs/Sahur.installing/someone.txt"), "else").unwrap();

		let cancelled = install(&mut second, &target, &mut |_, _| false, &mut |_| Ok(()), &mut |_| Ok(()));
		assert_eq!(cancelled, Err(Failure::Cancelled));
		assert_eq!(manifest(&target).unwrap().version, "1.0.0");

		place(&mut second, &target).unwrap();
		assert_eq!(manifest(&target).unwrap().version, "2.0.0");
		assert!(root.join("Programs/Sahur.installing/someone.txt").exists());
		assert!(!root.join("Programs/Sahur.previous").exists());

		fs::remove_dir_all(root).unwrap();
	}

	#[test]
	fn ignores_a_manifest_that_climbs_out() {
		let root = std::env::temp_dir().join(format!("sahur-manifest-{}", std::process::id()));
		fs::create_dir_all(root.join("Sahur")).unwrap();
		fs::write(root.join("precious.txt"), "").unwrap();
		fs::write(root.join("Sahur/sahur-install.json"), r#"{"version":"1","files":["../precious.txt"]}"#).unwrap();

		remove(&root.join("Sahur"), &mut |_| {}).unwrap();
		assert!(root.join("precious.txt").exists());
		assert!(!root.join("Sahur").exists());

		fs::remove_dir_all(root).unwrap();
	}
}
