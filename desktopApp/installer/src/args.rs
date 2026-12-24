use std::path::PathBuf;

#[derive(Debug, Default, PartialEq)]
pub struct Args {
	pub silent: bool,
	pub launch: bool,
	pub update: bool,
	pub uninstall: bool,
	pub dir: Option<PathBuf>,
	pub file: Option<PathBuf>,
}

pub fn parse(arguments: impl Iterator<Item = String>) -> Result<Args, String> {
	let mut args = Args::default();

	for argument in arguments {
		match argument.as_str() {
			"--silent" => args.silent = true,
			"--launch" => args.launch = true,
			"--update" => args.update = true,
			"--uninstall" => args.uninstall = true,
			other => {
				if let Some(file) = other.strip_prefix("--file=") {
					args.file = Some(PathBuf::from(file));
					continue;
				}

				let Some(dir) = other.strip_prefix("--dir=") else {
					return Err(format!("Unknown option: {other}"));
				};

				let dir = PathBuf::from(dir.trim_matches('"'));

				if !dir.is_absolute() {
					return Err("--dir needs a full path, such as --dir=C:\\Apps\\Sahur".to_string());
				}

				args.dir = Some(dir);
			}
		}
	}

	if args.uninstall && (args.update || args.launch) {
		return Err("--uninstall cannot be combined with --update or --launch".to_string());
	}

	Ok(args)
}

#[cfg(test)]
mod tests {
	use super::*;

	fn parsed(arguments: &[&str]) -> Result<Args, String> {
		parse(arguments.iter().map(|argument| argument.to_string()))
	}

	#[test]
	fn reads_every_option() {
		let dir = std::env::temp_dir().join("with a space");
		let args = parsed(&["--silent", "--launch", "--update", &format!("--dir={}", dir.display())]).unwrap();

		assert_eq!(args, Args { silent: true, launch: true, update: true, uninstall: false, dir: Some(dir), file: None });
		assert_eq!(parsed(&[]).unwrap(), Args::default());
		assert!(parsed(&["--uninstall", "--silent"]).unwrap().uninstall);
	}

	#[test]
	fn refuses_what_it_does_not_know() {
		assert!(parsed(&["--quiet"]).is_err());
		assert!(parsed(&["--dir=relative/path"]).is_err());
		assert!(parsed(&["--dir="]).is_err());
		assert!(parsed(&["--uninstall", "--update"]).is_err());
	}
}
