use std::fs::{self, File};
use std::io::Write;
use std::os::windows::ffi::{OsStrExt, OsStringExt};
use std::os::windows::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

use sahur_installer::args::Args;
use sahur_installer::folder;
use sahur_installer::online::{self, Release};
use sahur_installer::payload::Payload;
use sahur_installer::Failure;
use windows::core::{w, Interface, GUID, HRESULT, PCWSTR, PWSTR};
use windows::Win32::Foundation::{CloseHandle, GetLastError, ERROR_ALREADY_EXISTS, HWND, LPARAM, WAIT_OBJECT_0, WPARAM};
use windows::Win32::Security::Credentials::{CredDeleteW, CredEnumerateW, CredFree, CREDENTIALW};
use windows::Win32::Storage::FileSystem::GetDiskFreeSpaceExW;
use windows::Win32::System::Com::{
	CoCreateInstance, CoInitializeEx, CoTaskMemFree, IPersistFile, CLSCTX_INPROC_SERVER, COINIT_APARTMENTTHREADED, STGM_READ,
};
use windows::Win32::System::Diagnostics::ToolHelp::{
	CreateToolhelp32Snapshot, Process32FirstW, Process32NextW, PROCESSENTRY32W, TH32CS_SNAPPROCESS,
};
use windows::Win32::System::SystemInformation::GetLocalTime;
use windows::Win32::System::Threading::{
	CreateMutexW, OpenProcess, QueryFullProcessImageNameW, TerminateProcess, WaitForSingleObject, PROCESS_NAME_WIN32, PROCESS_QUERY_LIMITED_INFORMATION,
	PROCESS_SYNCHRONIZE, PROCESS_TERMINATE,
};
use windows::Win32::UI::Shell::{
	FileOpenDialog, IFileOpenDialog, IShellItem, IShellLinkW, SHChangeNotify, SHCreateItemFromParsingName, SHGetKnownFolderPath, ShellLink,
	FOLDERID_Desktop, FOLDERID_Programs, FOS_FORCEFILESYSTEM, FOS_PICKFOLDERS, KF_FLAG_DEFAULT, SHCNE_ASSOCCHANGED, SHCNF_IDLIST, SIGDN_FILESYSPATH,
};
use windows::Win32::UI::WindowsAndMessaging::{
	EnumWindows, GetWindowThreadProcessId, IsWindowVisible, MessageBoxW, PostMessageW, IDOK, MB_ICONERROR, MB_ICONINFORMATION, MB_ICONQUESTION, MB_OKCANCEL, WM_CLOSE,
};
use windows_registry::CURRENT_USER;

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
	pub options: Options,
	pub moved: Option<PathBuf>,
}

pub fn wide(text: impl AsRef<std::ffi::OsStr>) -> Vec<u16> {
	text.as_ref().encode_wide().chain([0]).collect()
}

pub fn log(message: &str) {
	let path = std::env::temp_dir().join("sahur-setup.log");
	let is_long = fs::metadata(&path).is_ok_and(|metadata| metadata.len() > 1 << 20);
	let Ok(mut file) = File::options().create(true).append(!is_long).write(true).truncate(is_long).open(path) else {
		return;
	};

	let now = unsafe { GetLocalTime() };
	let (year, month, day, hour, minute, second) = (now.wYear, now.wMonth, now.wDay, now.wHour, now.wMinute, now.wSecond);
	let _ = writeln!(file, "{year}-{month:02}-{day:02} {hour:02}:{minute:02}:{second:02} [{}] {message}", std::process::id());
}

pub fn show_log() {
	let _ = Command::new("notepad.exe").arg(std::env::temp_dir().join("sahur-setup.log")).spawn();
}

pub fn tell(text: &str, is_error: bool) {
	unsafe { MessageBoxW(None, PCWSTR(wide(text).as_ptr()), PCWSTR(wide("Сахур").as_ptr()), if is_error { MB_ICONERROR } else { MB_ICONINFORMATION }) };
}

pub fn ask(text: &str) -> bool {
	unsafe { MessageBoxW(None, PCWSTR(wide(text).as_ptr()), PCWSTR(wide("Сахур").as_ptr()), MB_OKCANCEL | MB_ICONQUESTION) == IDOK }
}

pub fn is_only_one() -> bool {
	unsafe {
		let _ = CoInitializeEx(None, COINIT_APARTMENTTHREADED);
		let mutex = CreateMutexW(None, false, w!("Local\\SahurSetup"));

		mutex.is_ok() && GetLastError() != ERROR_ALREADY_EXISTS
	}
}

pub fn has_window() -> bool {
	wry::webview_version().is_ok()
}

pub fn default_folder() -> PathBuf {
	PathBuf::from(std::env::var_os("LOCALAPPDATA").unwrap_or_default()).join("Programs\\Sahur")
}

fn known_folder(id: &GUID) -> Result<PathBuf, String> {
	unsafe {
		let text = SHGetKnownFolderPath(id, KF_FLAG_DEFAULT, None).map_err(|e| format!("a system folder is missing: {e}"))?;
		let path = PathBuf::from(std::ffi::OsString::from_wide(text.as_wide()));
		CoTaskMemFree(Some(text.0 as _));

		Ok(path)
	}
}

fn is_inside(path: &Path, folder: &Path) -> bool {
	let plain = |path: &Path| fs::canonicalize(path).unwrap_or_else(|_| path.to_path_buf()).to_string_lossy().trim_start_matches("\\\\?\\").to_lowercase();

	Path::new(&plain(path)).starts_with(plain(folder))
}

fn shortcuts() -> Result<[PathBuf; 2], String> {
	Ok([known_folder(&FOLDERID_Desktop)?.join("Сахур.lnk"), known_folder(&FOLDERID_Programs)?.join("Сахур.lnk")])
}

fn opens(shortcut: &Path, folder: &Path) -> bool {
	if !shortcut.exists() {
		return false;
	}

	let target = || -> windows::core::Result<PathBuf> {
		unsafe {
			let link: IShellLinkW = CoCreateInstance(&ShellLink, None, CLSCTX_INPROC_SERVER)?;
			link.cast::<IPersistFile>()?.Load(PCWSTR(wide(shortcut).as_ptr()), STGM_READ)?;
			let mut text = [0u16; 1024];
			link.GetPath(&mut text, std::ptr::null_mut(), 0)?;

			Ok(PathBuf::from(String::from_utf16_lossy(&text).trim_end_matches('\0')))
		}
	};

	target().is_ok_and(|target| is_inside(&target, folder))
}

fn command_program(key: &str, name: &str) -> Option<PathBuf> {
	let command = CURRENT_USER.open(key).ok()?.get_string(name).ok()?;

	Some(PathBuf::from(command.trim_start_matches('"').split('"').next()?))
}

pub fn read_existing() -> (Option<PathBuf>, Options) {
	let existing = CURRENT_USER
		.open("Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Sahur")
		.and_then(|key| key.get_string("InstallLocation"))
		.map(PathBuf::from)
		.ok()
		.filter(|path| folder::manifest(path).is_some());

	let Some(existing) = existing else {
		return (None, Options { desktop: true, start_menu: true, startup: false });
	};

	let [desktop, start_menu] = shortcuts().map(|links| links.map(|link| opens(&link, &existing))).unwrap_or_default();
	let startup = command_program("Software\\Microsoft\\Windows\\CurrentVersion\\Run", "Sahur").is_some_and(|program| is_inside(&program, &existing));

	(Some(existing), Options { desktop, start_menu, startup })
}

fn unregister(target: &Path) {
	for link in shortcuts().into_iter().flatten().filter(|link| opens(link, target)) {
		log(&format!("removing {}: {:?}", link.display(), fs::remove_file(&link)));
	}

	if command_program("Software\\Microsoft\\Windows\\CurrentVersion\\Run", "Sahur").is_some_and(|program| is_inside(&program, target)) {
		let key = CURRENT_USER.create("Software\\Microsoft\\Windows\\CurrentVersion\\Run");
		log(&format!("removing the startup entry: {:?}", key.and_then(|key| key.remove_value("Sahur"))));
	}

	if command_program("Software\\Classes\\sahur\\shell\\open\\command", "").is_some_and(|program| is_inside(&program, target)) {
		log(&format!("removing the sahur:// links: {:?}", CURRENT_USER.remove_tree("Software\\Classes\\sahur")));
	}

	let location = command_program("Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Sahur", "InstallLocation");

	if location.is_some_and(|location| is_inside(&location, target)) {
		let removed = CURRENT_USER.remove_tree("Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Sahur");
		log(&format!("removing the entry in the list of apps: {removed:?}"));
	}

	unsafe { SHChangeNotify(SHCNE_ASSOCCHANGED, SHCNF_IDLIST, None, None) };
}

fn close_app(target: &Path) -> Result<(), String> {
	let mut running = Vec::new();

	unsafe {
		let snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0).map_err(|e| format!("The running programs cannot be listed: {e}"))?;
		let mut entry = PROCESSENTRY32W { dwSize: size_of::<PROCESSENTRY32W>() as u32, ..Default::default() };
		let mut has_entry = Process32FirstW(snapshot, &mut entry).is_ok();

		while has_entry {
			let name = String::from_utf16_lossy(&entry.szExeFile);
			let name = name.split('\0').next().unwrap_or_default();

			if name.eq_ignore_ascii_case("Sahur.exe") || name.eq_ignore_ascii_case("sahur-login.exe") {
				let access = PROCESS_QUERY_LIMITED_INFORMATION | PROCESS_SYNCHRONIZE | PROCESS_TERMINATE;

				if let Ok(process) = OpenProcess(access, false, entry.th32ProcessID) {
					let mut text = [0u16; 2048];
					let mut length = text.len() as u32;
					let has_path = QueryFullProcessImageNameW(process, PROCESS_NAME_WIN32, PWSTR(text.as_mut_ptr()), &mut length).is_ok();

					if has_path && is_inside(Path::new(&String::from_utf16_lossy(&text[..length as usize])), target) {
						running.push((entry.th32ProcessID, process));
					} else {
						let _ = CloseHandle(process);
					}
				}
			}

			has_entry = Process32NextW(snapshot, &mut entry).is_ok();
		}

		let _ = CloseHandle(snapshot);
	}

	if running.is_empty() {
		return Ok(());
	}

	log(&format!("asking {} running process(es) to close", running.len()));

	unsafe extern "system" fn ask(window: HWND, ids: LPARAM) -> windows::core::BOOL {
		let ids = &*(ids.0 as *const Vec<u32>);
		let mut id = 0;
		GetWindowThreadProcessId(window, Some(&mut id));

		if ids.contains(&id) && IsWindowVisible(window).as_bool() {
			let _ = PostMessageW(Some(window), WM_CLOSE, WPARAM(0), LPARAM(0));
		}

		true.into()
	}

	let ids: Vec<u32> = running.iter().map(|(id, _)| *id).collect();
	let deadline = Instant::now() + Duration::from_secs(10);
	let mut is_closed = true;

	unsafe {
		let _ = EnumWindows(Some(ask), LPARAM(&ids as *const Vec<u32> as isize));

		for (id, process) in running {
			let left = deadline.saturating_duration_since(Instant::now()).as_millis() as u32;

			if WaitForSingleObject(process, left) != WAIT_OBJECT_0 {
				log(&format!("process {id} did not close, so it is ended"));
				let _ = TerminateProcess(process, 0);
				is_closed &= WaitForSingleObject(process, 5000) == WAIT_OBJECT_0;
			}

			let _ = CloseHandle(process);
		}
	}

	if !is_closed {
		return Err("Сахур is still running. Close it and try again.".to_string());
	}

	Ok(())
}

pub fn install(setup: &mut Setup, chosen: &Path, options: Options, progress: &mut dyn FnMut(&str, f64) -> bool) -> Result<PathBuf, Failure> {
	let Some(release) = setup.release.clone().filter(|_| setup.payload.is_none()) else {
		return place(setup, chosen, options, progress);
	};

	folder::choose(chosen)?;
	let file = std::env::temp_dir().join(format!("sahur-{}-{}.exe", release.version, std::process::id()));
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
	let (version, size) = (payload.version.clone(), payload.unpacked + payload.stub);
	log(&format!("installing {version} into {}", target.display()));

	if let Some(disk) = target.ancestors().find(|folder| folder.is_dir()) {
		let mut free = 0u64;
		let has_answer = unsafe { GetDiskFreeSpaceExW(PCWSTR(wide(disk).as_ptr()), Some(&mut free), None, None).is_ok() };

		if has_answer && free < size + (32 << 20) {
			let (needed, free) = ((size >> 20) + 32, free >> 20);
			return Err(Failure::Message(format!("There is not enough space on this disk: {needed} MB are needed and {free} MB are free.")));
		}
	}

	let is_new = folder::manifest(&target).is_none();

	let mut register = |target: &Path| -> Result<(), String> {
		let exe = target.join("Sahur.exe");
		let program = exe.to_string_lossy();
		let uninstaller = target.join("uninstall.exe");
		let uninstaller = uninstaller.to_string_lossy();

		let write = || -> windows::core::Result<()> {
			let key = CURRENT_USER.create("Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Sahur")?;
			key.set_string("DisplayName", "Сахур")?;
			key.set_string("DisplayVersion", &version)?;
			key.set_string("DisplayIcon", format!("{program},0"))?;
			key.set_string("Publisher", "xxyzaxis")?;
			key.set_string("InstallLocation", target.to_string_lossy())?;
			key.set_string("UninstallString", format!("\"{uninstaller}\" --uninstall"))?;
			key.set_string("QuietUninstallString", format!("\"{uninstaller}\" --uninstall --silent"))?;
			key.set_u32("EstimatedSize", (size / 1024) as u32)?;
			key.set_u32("NoModify", 1)?;
			key.set_u32("NoRepair", 1)?;

			let key = CURRENT_USER.create("Software\\Classes\\sahur")?;
			key.set_string("", "URL:Sahur")?;
			key.set_string("URL Protocol", "")?;
			key.create("DefaultIcon")?.set_string("", format!("\"{program}\",0"))?;
			key.create("shell\\open\\command")?.set_string("", format!("\"{program}\" \"%1\""))?;

			let key = CURRENT_USER.create("Software\\Microsoft\\Windows\\CurrentVersion\\Run")?;

			if options.startup {
				key.set_string("Sahur", format!("\"{program}\""))?;
			} else if command_program("Software\\Microsoft\\Windows\\CurrentVersion\\Run", "Sahur").is_some() {
				key.remove_value("Sahur")?;
			}

			Ok(())
		};

		if let Err(e) = write() {
			if is_new {
				unregister(target);
			}

			return Err(format!("Windows did not accept the app's registration: {e}"));
		}

		for (link, is_wanted) in shortcuts().into_iter().flatten().zip([options.desktop, options.start_menu]) {
			if !is_wanted {
				if opens(&link, target) {
					let _ = fs::remove_file(&link);
				}

				continue;
			}

			let save = || -> windows::core::Result<()> {
				unsafe {
					let shell_link: IShellLinkW = CoCreateInstance(&ShellLink, None, CLSCTX_INPROC_SERVER)?;
					shell_link.SetPath(PCWSTR(wide(&exe).as_ptr()))?;
					shell_link.SetWorkingDirectory(PCWSTR(wide(target).as_ptr()))?;
					shell_link.SetIconLocation(PCWSTR(wide(&exe).as_ptr()), 0)?;
					shell_link.SetDescription(PCWSTR(wide("Сахур").as_ptr()))?;
					shell_link.cast::<IPersistFile>()?.Save(PCWSTR(wide(&link).as_ptr()), true)
				}
			};

			let _ = link.parent().map(fs::create_dir_all);

			if let Err(e) = save() {
				log(&format!("the shortcut {} was not created: {e}", link.display()));
			}
		}

		unsafe { SHChangeNotify(SHCNE_ASSOCCHANGED, SHCNF_IDLIST, None, None) };

		Ok(())
	};

	folder::install(payload, &target, progress, &mut close_app, &mut register)?;
	log(&format!("installed {version} into {}", target.display()));

	let moved_from = setup.existing.take().filter(|existing| !(is_inside(existing, &target) && is_inside(&target, existing)));

	if let Some(existing) = moved_from.filter(|existing| folder::manifest(existing).is_some()) {
		let removed = close_app(&existing).and_then(|()| folder::remove(&existing, &mut |_| {}));
		log(&format!("removing the copy in {}: {removed:?}", existing.display()));
	}

	setup.existing = Some(target.clone());

	Ok(target)
}

pub fn uninstall(setup: &mut Setup, deletes_data: bool, progress: &mut dyn FnMut(f64)) -> Result<(), Failure> {
	let target = [setup.args.dir.clone(), setup.exe.parent().map(Path::to_path_buf), setup.existing.clone()]
		.into_iter()
		.flatten()
		.find(|folder| folder::manifest(folder).is_some());

	let Some(target) = target else {
		return Err(Failure::Message("No installed Сахур was found, so nothing was removed.".to_string()));
	};

	log(&format!("removing {}", target.display()));
	close_app(&target)?;

	let mut moved = None;

	if setup.exe.exists() && is_inside(&setup.exe, &target) {
		let name = format!("sahur-uninstall-{}.exe", std::process::id());
		moved = [Some(std::env::temp_dir()), target.parent().map(Path::to_path_buf)]
			.into_iter()
			.flatten()
			.map(|folder| folder.join(&name))
			.find(|path| fs::rename(&setup.exe, path).is_ok());

		if moved.is_none() {
			return Err(Failure::Message("The uninstaller cannot step out of the app's folder. Try again.".to_string()));
		}
	}

	if let Err(message) = folder::remove(&target, progress) {
		if let Some(moved) = moved {
			let _ = fs::create_dir_all(&target);
			let _ = fs::rename(moved, &setup.exe);
		}

		return Err(Failure::Message(message));
	}

	unregister(&target);

	setup.moved = moved;

	if deletes_data {
		for (variable, folder) in [("APPDATA", "Sahur"), ("LOCALAPPDATA", "Sahur\\cache")] {
			if let Some(base) = std::env::var_os(variable).map(PathBuf::from).filter(|base| base.is_absolute()) {
				let removed = fs::remove_dir_all(base.join(folder));
				log(&format!("deleting the data in {}: {removed:?}", base.join(folder).display()));
			}
		}

		if let Some(base) = std::env::var_os("LOCALAPPDATA") {
			let _ = fs::remove_dir(Path::new(&base).join("Sahur"));
		}

		let _ = CURRENT_USER.remove_tree("Software\\JavaSoft\\Prefs\\com\\sahur");

		unsafe {
			let mut count = 0;
			let mut found: *mut *mut CREDENTIALW = std::ptr::null_mut();

			if CredEnumerateW(None, None, &mut count, &mut found).is_ok() {
				for credential in std::slice::from_raw_parts(found, count as usize) {
					let name = (**credential).TargetName;

					if name.to_string().is_ok_and(|name| name.ends_with(".com.sahur.app")) {
						let _ = CredDeleteW(PCWSTR(name.0), (**credential).Type, None);
					}
				}

				CredFree(found as _);
			}
		}
	}

	log("removed");

	Ok(())
}

pub fn delete_uninstaller(setup: &Setup) {
	let Some((folder, name)) = setup.moved.as_deref().and_then(|moved| Some((moved.parent()?, moved.file_name()?.to_str()?))) else {
		return;
	};

	let _ = Command::new("cmd.exe")
		.raw_arg(format!("/d /c ping -n 3 127.0.0.1 >nul & del /f /q {name} & ping -n 10 127.0.0.1 >nul & del /f /q {name}"))
		.current_dir(folder)
		.stdin(Stdio::null())
		.stdout(Stdio::null())
		.stderr(Stdio::null())
		.creation_flags(0x08000000)
		.spawn();
}

pub fn launch(folder: &Path) -> Result<(), String> {
	Command::new(folder.join("Sahur.exe"))
		.current_dir(folder)
		.env_remove("_JPACKAGE_LAUNCHER")
		.stdin(Stdio::null())
		.stdout(Stdio::null())
		.stderr(Stdio::null())
		.spawn()
		.map(|_| ())
		.map_err(|e| {
			log(&format!("the app did not start: {e}"));
			format!("Сахур could not be opened: {e}")
		})
}

pub fn pick_folder(owner: isize, start: &Path) -> Option<PathBuf> {
	unsafe {
		let _: HRESULT = CoInitializeEx(None, COINIT_APARTMENTTHREADED);
		let dialog: IFileOpenDialog = CoCreateInstance(&FileOpenDialog, None, CLSCTX_INPROC_SERVER).ok()?;
		dialog.SetOptions(dialog.GetOptions().ok()? | FOS_PICKFOLDERS | FOS_FORCEFILESYSTEM).ok()?;

		if let Some(folder) = start.ancestors().find(|folder| folder.is_dir()) {
			if let Ok(item) = SHCreateItemFromParsingName::<_, _, IShellItem>(PCWSTR(wide(folder).as_ptr()), None) {
				let _ = dialog.SetFolder(&item);
			}
		}

		dialog.Show(Some(HWND(owner as _))).ok()?;
		let text = dialog.GetResult().ok()?.GetDisplayName(SIGDN_FILESYSPATH).ok()?;
		let path = PathBuf::from(std::ffi::OsString::from_wide(text.as_wide()));
		CoTaskMemFree(Some(text.0 as _));

		Some(path)
	}
}
