use std::path::{Path, PathBuf};

use sahur_installer::payload;

fn main() {
	let mut options: [Option<String>; 4] = Default::default();

	for argument in std::env::args().skip(1) {
		let slot = ["--stub=", "--app=", "--version=", "--out="].iter().position(|name| argument.starts_with(name));

		let Some(slot) = slot else {
			eprintln!("Unknown option: {argument}");
			std::process::exit(3);
		};

		options[slot] = argument.split_once('=').map(|(_, value)| value.to_string());
	}

	let [stub, Some(app), Some(version), Some(out)] = options else {
		eprintln!("sahur-pack [--stub=<sahur-setup.exe>] --app=<app folder> --version=<version> --out=<setup.exe>");
		std::process::exit(3);
	};

	match payload::pack(stub.map(PathBuf::from).as_deref(), Path::new(&app), &version, Path::new(&out)) {
		Ok(packed) => println!("{out}: {:.1} MB of app", packed as f64 / 1048576.0),
		Err(message) => {
			eprintln!("{message}");
			std::process::exit(1);
		}
	}
}
