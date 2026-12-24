#![cfg_attr(windows, windows_subsystem = "windows")]

#[cfg(windows)]
mod system;
#[cfg(windows)]
mod window;

#[cfg(windows)]
fn main() {
	use std::path::PathBuf;

	use sahur_installer::payload::Payload;
	use sahur_installer::{args, folder, online, Failure};
	use windows::core::w;
	use windows::Win32::Foundation::{GetLastError, ERROR_ALREADY_EXISTS};
	use windows::Win32::System::Com::{CoInitializeEx, COINIT_APARTMENTTHREADED};
	use windows::Win32::System::Threading::CreateMutexW;
	use windows::Win32::UI::WindowsAndMessaging::{IDOK, MB_ICONERROR, MB_ICONINFORMATION, MB_ICONQUESTION, MB_OKCANCEL};

	let is_silent = std::env::args().any(|argument| argument == "--silent");

	std::panic::set_hook(Box::new(move |info| {
		system::log(&format!("stopped: {info}"));

		if !is_silent {
			system::message_box("The installer stopped working. Details are in sahur-setup.log in the temporary folder.", MB_ICONERROR);
		}

		std::process::exit(1);
	}));

	let stop = |message: &str, code: i32| -> ! {
		system::log(message);

		if !is_silent {
			system::message_box(message, MB_ICONERROR);
		}

		std::process::exit(code);
	};

	system::log(&format!("started with {:?}", std::env::args().skip(1).collect::<Vec<_>>()));

	let mut args = args::parse(std::env::args().skip(1)).unwrap_or_else(|message| stop(&message, 3));
	let exe = std::env::current_exe().unwrap_or_else(|e| stop(&format!("The installer cannot find itself: {e}"), 1));
	let payload = Payload::open(&exe).unwrap_or_else(|_| stop("This installer is damaged. Download it again.", 1));
	let _ = std::env::set_current_dir(std::env::temp_dir());

	let mutex = unsafe { CreateMutexW(None, false, w!("Local\\SahurSetup")) };

	if mutex.is_err() || unsafe { GetLastError() } == ERROR_ALREADY_EXISTS {
		stop("Another Сахур installer is already open.", 1);
	}

	unsafe {
		let _ = CoInitializeEx(None, COINIT_APARTMENTTHREADED);
	}

	let is_uninstaller = exe.file_name().is_some_and(|name| name.eq_ignore_ascii_case("uninstall.exe")) || exe.with_file_name("sahur-install.json").exists();
	let is_uninstall = args.uninstall || payload.is_none() && is_uninstaller;
	let (existing, options) = system::read_existing();
	let mut release = None;

	if payload.is_none() && !is_uninstall && (existing.is_some() || is_silent) {
		let installed = existing.as_deref().and_then(folder::manifest).map(|manifest| manifest.version);

		match online::latest() {
			Ok(found) if installed.as_deref().is_none_or(|installed| online::is_newer(&found.version, installed)) => release = Some(found),
			answer => {
				let Some(folder) = existing.as_deref() else {
					stop(&answer.err().unwrap_or_default(), 1);
				};

				system::log(&format!("nothing newer to install: {:?}", answer.err()));

				if !is_silent || args.launch {
					system::launch(folder).unwrap_or_else(|message| stop(&message, 1));
				}

				std::process::exit(0);
			}
		}

		args.update |= installed.is_some();
	}

	let default = PathBuf::from(std::env::var_os("LOCALAPPDATA").unwrap_or_default()).join("Programs\\Sahur");
	let chosen = args.dir.clone().or_else(|| existing.clone()).unwrap_or(default);
	let launches = args.launch || args.update;
	let mut setup = system::Setup { args, exe, payload, release, existing, options, moved: None };

	if !is_silent {
		if wry::webview_version().is_ok() {
			setup = window::open(setup, chosen.clone(), is_uninstall);
		}

		system::log("there is no WebView2, so plain messages are shown");

		if setup.payload.is_none() && setup.release.is_none() && !is_uninstall {
			setup.release = Some(online::latest().unwrap_or_else(|message| stop(&message, 1)));
		}

		let question = if is_uninstall { "Uninstall Сахур? Your settings and history are kept." } else { "Install Сахур?" };

		if !setup.args.update && system::message_box(question, MB_OKCANCEL | MB_ICONQUESTION) != IDOK {
			std::process::exit(2);
		}
	}

	let done = if is_uninstall {
		system::uninstall(&mut setup, false, &mut |_| {})
	} else {
		system::install(&mut setup, &chosen, options, &mut |_, _| true).and_then(|folder| {
			if launches || !is_silent {
				system::launch(&folder)?;
			}

			Ok(())
		})
	};

	match done {
		Err(Failure::Message(message)) => stop(&message, 1),
		Err(Failure::Cancelled) => std::process::exit(2),
		Ok(()) => {
			if is_uninstall && !is_silent {
				system::message_box("Сахур was removed.", MB_ICONINFORMATION);
			}

			system::delete_uninstaller(&setup);
		}
	}
}

#[cfg(not(windows))]
fn main() {
	eprintln!("The installer only runs on Windows");
	std::process::exit(1);
}
