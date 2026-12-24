use std::fs::{self, File};
use std::io::{IsTerminal, Write};
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

use sahur_installer::args::Args;
use sahur_installer::folder;
use sahur_installer::online::{self, Release};
use sahur_installer::payload::Payload;
use sahur_installer::Failure;

#[derive(Clone, Copy)]
pub struct Options {
	pub desktop: bool,
	pub start_menu: bool,
	pub startup: bool,
}

pub struct Setup {
	pub args: Args,
	pub exe: PathBuf,
	pub payload: Option<Payload>,
	pub release: Option<Release>,
	pub existing: Option<PathBuf>,
	#[cfg_attr(not(feature = "window"), allow(dead_code))]
	pub options: Options,
}

fn home() -> PathBuf {
	std::env::var_os("HOME").map(PathBuf::from).unwrap_or_else(std::env::temp_dir)
}

fn xdg(variable: &str, otherwise: &str) -> PathBuf {
	std::env::var_os(variable).map(PathBuf::from).filter(|folder| folder.is_absolute()).unwrap_or_else(|| home().join(otherwise))
}

fn run(program: &str, arguments: &[&str]) -> Option<String> {
	let done = Command::new(program).args(arguments).stdin(Stdio::null()).stderr(Stdio::null()).output().ok()?;

	done.status.success().then(|| String::from_utf8_lossy(&done.stdout).trim_end().to_string())
}

pub fn log(message: &str) {
	let path = std::env::temp_dir().join("sahur-setup.log");
	let is_long = fs::metadata(&path).is_ok_and(|metadata| metadata.len() > 1 << 20);
	let Ok(mut file) = File::options().create(true).append(!is_long).write(true).truncate(is_long).open(path) else {
		return;
	};

	let now = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_secs();
	let _ = writeln!(file, "{now} [{}] {message}", std::process::id());
}

#[cfg(feature = "window")]
pub fn show_log() {
	let path = std::env::temp_dir().join("sahur-setup.log");
	let mut viewer = Command::new(if cfg!(target_os = "macos") { "open" } else { "xdg-open" });

	if cfg!(target_os = "macos") {
		viewer.arg("-t");
	}

	let _ = viewer.arg(path).spawn();
}

pub fn tell(text: &str, is_error: bool) {
	eprintln!("{text}");

	if std::io::stderr().is_terminal() {
		return;
	}

	if cfg!(target_os = "macos") {
		run("osascript", &["-e", "on run words", "-e", "display dialog (item 1 of words) with title \"Сахур\" buttons {\"OK\"} default button 1", "-e", "end run", text]);
	} else {
		run("zenity", &[if is_error { "--error" } else { "--info" }, "--no-markup", "--title=Сахур", &format!("--text={text}")]);
	}
}

pub fn ask(text: &str) -> bool {
	if std::io::stderr().is_terminal() {
		return true;
	}

	if cfg!(target_os = "macos") {
		run("osascript", &["-e", "on run words", "-e", "display dialog (item 1 of words) with title \"Сахур\"", "-e", "end run", text]).is_some()
	} else {
		run("zenity", &["--question", "--no-markup", "--title=Сахур", &format!("--text={text}")]).is_some()
	}
}

pub fn is_only_one() -> bool {
	let name = format!("sahur-setup-{}.lock", home().to_string_lossy().bytes().fold(7u32, |sum, byte| sum.wrapping_mul(31).wrapping_add(byte as u32)));
	let Ok(file) = File::options().create(true).append(true).open(std::env::temp_dir().join(name)) else {
		return true;
	};

	let is_free = file.try_lock().is_ok();
	std::mem::forget(file);

	is_free
}

#[cfg(feature = "window")]
pub fn has_window() -> bool {
	cfg!(target_os = "macos") || ["DISPLAY", "WAYLAND_DISPLAY"].iter().any(|name| std::env::var_os(name).is_some_and(|value| !value.is_empty()))
}

pub fn default_folder() -> PathBuf {
	if !cfg!(target_os = "macos") {
		return home().join(".local/opt/Sahur");
	}

	let probe = Path::new("/Applications").join(format!(".sahur-{}", std::process::id()));
	let is_open = fs::create_dir(&probe).is_ok();
	let _ = fs::remove_dir(&probe);

	if is_open { PathBuf::from("/Applications/Sahur.app") } else { home().join("Applications/Sahur.app") }
}

fn entry() -> PathBuf {
	xdg("XDG_DATA_HOME", ".local/share").join("applications/sahur.desktop")
}

fn startup() -> PathBuf {
	if cfg!(target_os = "macos") {
		return home().join("Library/LaunchAgents/com.sahur.app.startup.plist");
	}

	xdg("XDG_CONFIG_HOME", ".config").join("autostart/sahur.desktop")
}

fn shortcut() -> Option<PathBuf> {
	if cfg!(target_os = "macos") {
		return None;
	}

	let folder = run("xdg-user-dir", &["DESKTOP"]).map(PathBuf::from).unwrap_or_else(|| home().join("Desktop"));

	(folder != home() && folder.is_dir()).then(|| folder.join("sahur.desktop"))
}

fn record() -> PathBuf {
	home().join("Library/Application Support/Sahur/installed")
}

pub fn read_existing() -> (Option<PathBuf>, Options) {
	let text = fs::read_to_string(if cfg!(target_os = "macos") { record() } else { entry() }).unwrap_or_default();
	let known = if cfg!(target_os = "macos") { Some(text.trim()) } else { text.lines().find_map(|line| line.strip_prefix("X-Sahur-Folder=")) };
	let existing = known.filter(|folder| !folder.is_empty()).map(PathBuf::from).into_iter().chain([default_folder()]).find(|folder| folder::manifest(folder).is_some());

	if existing.is_none() {
		return (None, Options { desktop: true, start_menu: true, startup: false });
	}

	let options = Options {
		desktop: shortcut().is_some_and(|link| link.exists()),
		start_menu: !text.contains("NoDisplay=true"),
		startup: startup().exists(),
	};

	(existing, options)
}

fn unregister(target: &Path) {
	let mut files = vec![entry(), startup(), entry().with_file_name("sahur-url-handler.desktop")];
	files.extend(shortcut());

	for file in files {
		if fs::read_to_string(&file).is_ok_and(|text| text.contains(&*target.to_string_lossy())) {
			log(&format!("removing {}: {:?}", file.display(), fs::remove_file(&file)));
		}
	}

	if cfg!(target_os = "macos") {
		let _ = fs::remove_file(record());
		return;
	}

	let _ = fs::remove_file(xdg("XDG_DATA_HOME", ".local/share").join("icons/hicolor/256x256/apps/sahur.png"));
	run("update-desktop-database", &[&entry().with_file_name("").to_string_lossy()]);
}

fn running(target: &Path) -> Vec<String> {
	let target = fs::canonicalize(target).unwrap_or_else(|_| target.to_path_buf());
	let ours = std::process::id().to_string();

	let found: Vec<(String, PathBuf)> = if cfg!(target_os = "macos") {
		let list = run("ps", &["-axo", "pid=,comm="]).unwrap_or_default();
		list.lines().filter_map(|line| line.trim().split_once(' ')).map(|(id, program)| (id.to_string(), PathBuf::from(program.trim()))).collect()
	} else {
		fs::read_dir("/proc").into_iter().flatten().flatten().filter_map(|entry| Some((entry.file_name().into_string().ok()?, fs::read_link(entry.path().join("exe")).ok()?))).collect()
	};

	found.into_iter().filter(|(id, program)| *id != ours && program.starts_with(&target) && !program.ends_with("sahur-launcher")).map(|(id, _)| id).collect()
}

fn close_app(target: &Path) -> Result<(), String> {
	for (signal, seconds) in [("-TERM", 10), ("-KILL", 5)] {
		let ids = running(target);

		if ids.is_empty() {
			return Ok(());
		}

		log(&format!("asking {} running process(es) to close with {signal}", ids.len()));

		for id in &ids {
			run("kill", &[signal, id]);
		}

		let deadline = Instant::now() + Duration::from_secs(seconds);

		while Instant::now() < deadline {
			if running(target).is_empty() {
				return Ok(());
			}

			std::thread::sleep(Duration::from_millis(100));
		}
	}

	Err("Сахур is still running. Close it and try again.".to_string())
}

pub fn install(setup: &mut Setup, chosen: &Path, options: Options, progress: &mut dyn FnMut(&str, f64) -> bool) -> Result<PathBuf, Failure> {
	let Some(release) = setup.release.clone().filter(|_| setup.payload.is_none()) else {
		return place(setup, chosen, options, progress);
	};

	folder::choose(chosen)?;
	let file = std::env::temp_dir().join(format!("sahur-{}-{}.pack", release.version, std::process::id()));
	log(&format!("downloading {}", release.version));

	let total = release.size.max(1) as f64;
	let done = online::download(&release, &file, &mut |count| progress("Downloading", count as f64 / total * 60.0)).and_then(|()| {
		setup.payload = Payload::open(&file).map_err(|e| format!("The download cannot be read: {e}"))?;
		place(setup, chosen, options, &mut |stage, percent| progress(stage, 60.0 + percent * 0.4))
	});

	setup.payload = None;
	let _ = fs::remove_file(&file);

	done
}

fn place(setup: &mut Setup, chosen: &Path, options: Options, progress: &mut dyn FnMut(&str, f64) -> bool) -> Result<PathBuf, Failure> {
	let Some(payload) = setup.payload.as_mut() else {
		return Err(Failure::Message("This copy holds no app to install. Download the installer again.".to_string()));
	};

	let target = folder::choose(chosen)?;
	let (version, size) = (payload.version.clone(), payload.unpacked);
	log(&format!("installing {version} into {}", target.display()));

	if target.to_string_lossy().contains(|c: char| c.is_control() || "\"`$\\%<>&".contains(c)) {
		return Err(Failure::Message(format!("{} cannot be used. Choose another folder.", target.display())));
	}

	if let Some(disk) = target.ancestors().find(|folder| folder.is_dir()) {
		let answer = run("df", &["-Pk", &disk.to_string_lossy()]);
		let free = answer.as_deref().and_then(|text| text.lines().nth(1)?.split_whitespace().rev().nth(2)?.parse::<u64>().ok());

		if let Some(free) = free.filter(|free| free * 1024 < size + (32 << 20)) {
			return Err(Failure::Message(format!("There is not enough space on this disk: {} MB are needed and {} MB are free.", (size >> 20) + 32, free >> 10)));
		}
	}

	folder::install(payload, &target, progress, &mut close_app, &mut |target| if cfg!(target_os = "macos") { register_mac(target, options) } else { register_linux(target, options) })?;
	log(&format!("installed {version} into {}", target.display()));

	let moved_from = setup.existing.take().filter(|existing| fs::canonicalize(existing).ok() != fs::canonicalize(&target).ok());

	if let Some(existing) = moved_from.filter(|existing| folder::manifest(existing).is_some()) {
		let removed = close_app(&existing).and_then(|()| folder::remove(&existing, &mut |_| {}));
		log(&format!("removing the copy in {}: {removed:?}", existing.display()));
	}

	setup.existing = Some(target.clone());

	Ok(target)
}

fn write(file: &Path, text: &[u8]) -> Result<(), String> {
	let folder = file.parent().unwrap_or(file);

	fs::create_dir_all(folder).and_then(|()| fs::write(file, text)).map_err(|e| format!("{} cannot be written: {e}", file.display()))
}

fn register_mac(target: &Path, options: Options) -> Result<(), String> {
	write(&record(), target.to_string_lossy().as_bytes())?;

	if !options.startup {
		let _ = fs::remove_file(startup());
	} else {
		let text = format!(
			r#"<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>Label</key>
	<string>com.sahur.app.startup</string>
	<key>ProgramArguments</key>
	<array>
		<string>/usr/bin/open</string>
		<string>{}</string>
	</array>
	<key>RunAtLoad</key>
	<true/>
</dict>
</plist>
"#,
			target.display()
		);
		write(&startup(), text.as_bytes())?;
	}

	run("/System/Library/Frameworks/CoreServices.framework/Frameworks/LaunchServices.framework/Support/lsregister", &["-f", &target.to_string_lossy()]);

	Ok(())
}

fn register_linux(target: &Path, options: Options) -> Result<(), String> {
	let folder = target.display();
	let icon = xdg("XDG_DATA_HOME", ".local/share").join("icons/hicolor/256x256/apps/sahur.png");
	write(&icon, include_bytes!("../../icons/sahur.png"))?;

	let text = |is_shown: bool| {
		format!(
			"[Desktop Entry]\nType=Application\nName=Сахур\nGenericName=Music Player\nGenericName[ru]=Музыкальный плеер\nExec=\"{folder}/bin/Sahur\" %u\nTryExec={folder}/bin/Sahur\nIcon={}\nTerminal=false\nCategories=AudioVideo;Audio;Player;Music;\nKeywords=music;audio;spotify;youtube;sahur;сахур;\nMimeType=x-scheme-handler/sahur;\nStartupWMClass=Sahur\nNoDisplay={}\nX-Sahur-Folder={folder}\nActions=uninstall;\n\n[Desktop Action uninstall]\nName=Uninstall\nName[ru]=Удалить\nExec=\"{folder}/bin/sahur-launcher\" --uninstall\n",
			icon.display(),
			!is_shown,
		)
	};

	write(&entry(), text(options.start_menu).as_bytes())?;

	if options.startup {
		write(&startup(), text(true).as_bytes())?;
	} else {
		let _ = fs::remove_file(startup());
	}

	if let Some(link) = shortcut() {
		if !options.desktop {
			let _ = fs::remove_file(&link);
		} else if write(&link, text(true).as_bytes()).is_ok() {
			let path = link.to_string_lossy();
			run("chmod", &["755", &path]);
			run("gio", &["set", &path, "metadata::trusted", "true"]);
		}
	}

	run("xdg-mime", &["default", "sahur.desktop", "x-scheme-handler/sahur"]);
	run("update-desktop-database", &[&entry().with_file_name("").to_string_lossy()]);
	run("gtk-update-icon-cache", &["-q", "-t", &xdg("XDG_DATA_HOME", ".local/share").join("icons/hicolor").to_string_lossy()]);

	Ok(())
}

pub fn uninstall(setup: &mut Setup, deletes_data: bool, progress: &mut dyn FnMut(f64)) -> Result<(), Failure> {
	let target = setup.args.dir.clone().into_iter().chain(setup.exe.ancestors().map(Path::to_path_buf)).chain(setup.existing.clone()).find(|folder| folder::manifest(folder).is_some());

	let Some(target) = target else {
		return Err(Failure::Message("No installed Сахур was found, so nothing was removed.".to_string()));
	};

	log(&format!("removing {}", target.display()));
	close_app(&target)?;
	folder::remove(&target, progress)?;
	unregister(&target);

	if deletes_data {
		let folders = if cfg!(target_os = "macos") {
			vec![home().join("Library/Application Support/Sahur"), home().join("Library/Caches/Sahur")]
		} else {
			vec![xdg("XDG_DATA_HOME", ".local/share").join("sahur"), xdg("XDG_CACHE_HOME", ".cache").join("sahur"), home().join(".java/.userPrefs/com/sahur")]
		};

		for folder in folders {
			log(&format!("deleting the data in {}: {:?}", folder.display(), fs::remove_dir_all(&folder)));
		}

		if cfg!(target_os = "macos") {
			for _ in 0..50 {
				if run("security", &["delete-generic-password", "-s", "com.sahur.app"]).is_none() {
					break;
				}
			}
		} else {
			run("secret-tool", &["clear", "service", "com.sahur.app"]);
		}
	}

	log("removed");

	Ok(())
}

pub fn delete_uninstaller(_: &Setup) {}

pub fn launch(folder: &Path) -> Result<(), String> {
	use std::os::unix::process::CommandExt;

	let mut app = if cfg!(target_os = "macos") { Command::new("open") } else { Command::new(folder.join("bin/Sahur")) };

	if cfg!(target_os = "macos") {
		app.arg(folder);
	}

	app.current_dir(home())
		.env_remove("_JPACKAGE_LAUNCHER")
		.stdin(Stdio::null())
		.stdout(Stdio::null())
		.stderr(Stdio::null())
		.process_group(0)
		.spawn()
		.map(|_| ())
		.map_err(|e| {
			log(&format!("the app did not start: {e}"));
			format!("Сахур could not be opened: {e}")
		})
}

#[cfg(target_os = "macos")]
pub fn pick_folder(start: &Path) -> Option<PathBuf> {
	let start = start.ancestors().skip(1).find(|folder| folder.is_dir())?.to_string_lossy().into_owned();

	run("osascript", &["-e", "on run words", "-e", "POSIX path of (choose folder default location (POSIX file (item 1 of words)))", "-e", "end run", &start]).map(PathBuf::from)
}
