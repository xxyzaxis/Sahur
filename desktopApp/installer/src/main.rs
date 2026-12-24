#![cfg_attr(windows, windows_subsystem = "windows")]

use std::io::{IsTerminal, Write};

use sahur_installer::payload::Payload;
use sahur_installer::{args, folder, online, Failure};

#[cfg_attr(not(windows), path = "unix.rs")]
mod system;
#[cfg(feature = "window")]
mod window;

fn main() {
	let is_silent = std::env::args().any(|argument| argument == "--silent");

	std::panic::set_hook(Box::new(move |info| {
		system::log(&format!("stopped: {info}"));

		if !is_silent {
			system::tell("The installer stopped working. Details are in sahur-setup.log in the temporary folder.", true);
		}

		std::process::exit(1);
	}));

	let stop = |message: &str, code: i32| -> ! {
		system::log(message);

		if !is_silent {
			system::tell(message, true);
		} else if cfg!(not(windows)) {
			eprintln!("{message}");
		}

		std::process::exit(code);
	};

	system::log(&format!("started with {:?}", std::env::args().skip(1).collect::<Vec<_>>()));

	let mut args = args::parse(std::env::args().skip(1)).unwrap_or_else(|message| stop(&message, 3));
	let exe = std::env::current_exe().unwrap_or_else(|e| stop(&format!("The installer cannot find itself: {e}"), 1));
	let payload = Payload::open(args.file.as_deref().unwrap_or(&exe)).unwrap_or_else(|_| stop("This installer is damaged. Download it again.", 1));
	let _ = std::env::set_current_dir(std::env::temp_dir());

	if !system::is_only_one() {
		stop("Another Сахур installer is already open.", 1);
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

	let chosen = args.dir.clone().or_else(|| existing.clone()).unwrap_or_else(system::default_folder);
	let launches = args.launch || args.update;
	let mut setup = system::Setup {
		args,
		exe,
		payload,
		release,
		existing,
		options,
		#[cfg(windows)]
		moved: None,
	};

	if !is_silent {
		#[cfg(feature = "window")]
		if system::has_window() {
			setup = window::open(setup, chosen.clone(), is_uninstall);
		}

		system::log("there is no web view, so plain messages are shown");

		if setup.payload.is_none() && setup.release.is_none() && !is_uninstall {
			setup.release = Some(online::latest().unwrap_or_else(|message| stop(&message, 1)));
		}

		let question = if is_uninstall { "Uninstall Сахур? Your settings and history are kept." } else { "Install Сахур?" };

		if !setup.args.update && !system::ask(question) {
			std::process::exit(2);
		}
	}

	let is_shown = cfg!(not(windows)) && std::io::stdout().is_terminal();

	let done = if is_uninstall {
		system::uninstall(&mut setup, false, &mut |_| {})
	} else {
		let mut last = 101;
		let mut report = |stage: &str, percent: f64| {
			if is_shown && last != percent as i32 {
				last = percent as i32;
				print!("\r\x1b[K{stage} {last}%");
				let _ = std::io::stdout().flush();
			}

			true
		};

		system::install(&mut setup, &chosen, options, &mut report).and_then(|folder| {
			if is_shown {
				println!("\r\x1b[KСахур is installed in {}", folder.display());
			}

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
				system::tell("Сахур was removed.", false);
			}

			system::delete_uninstaller(&setup);
		}
	}
}
