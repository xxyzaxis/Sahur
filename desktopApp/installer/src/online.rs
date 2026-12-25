use std::fs::File;
use std::io::{Read, Write};
use std::path::Path;
use std::time::Duration;

use serde_json::Value;
use sha2::{Digest, Sha256};

use crate::Failure;

#[derive(Debug, Clone, PartialEq)]
pub struct Release {
	pub version: String,
	pub size: u64,
	url: String,
	digest: String,
}

pub fn read(answer: &Value, ending: &str) -> Option<Release> {
	let version = answer.get("tag_name")?.as_str()?.trim_start_matches('v').to_string();

	answer.get("assets")?.as_array()?.iter().find_map(|asset| {
		let text = |key: &str| asset.get(key).and_then(Value::as_str);
		let url = text("browser_download_url")?;
		let digest = text("digest")?.strip_prefix("sha256:")?;
		let is_ours = text("name")?.ends_with(ending) && url.starts_with("https://github.com/xxyzaxis/Sahur/releases/download/");

		(is_ours && digest.len() == 64).then(|| Release {
			version: version.clone(),
			size: asset.get("size").and_then(Value::as_u64).unwrap_or(0),
			url: url.to_string(),
			digest: digest.to_lowercase(),
		})
	})
}

pub fn is_newer(found: &str, installed: &str) -> bool {
	let parts = |text: &str| -> Vec<u64> { text.split('.').map(|part| part.chars().take_while(char::is_ascii_digit).collect::<String>().parse().unwrap_or(0)).collect() };

	parts(found) > parts(installed)
}

fn agent(limit: Option<Duration>) -> ureq::Agent {
	ureq::Agent::config_builder()
		.timeout_global(limit)
		.timeout_connect(Some(Duration::from_secs(10)))
		.timeout_recv_response(Some(Duration::from_secs(30)))
		.user_agent("Sahur-Launcher")
		.tls_config(ureq::tls::TlsConfig::builder().provider(ureq::tls::TlsProvider::NativeTls).root_certs(ureq::tls::RootCerts::PlatformVerifier).build())
		.build()
		.into()
}

pub fn latest() -> Result<Release, String> {
	let mut answer = agent(Some(Duration::from_secs(12)))
		.get("https://api.github.com/repos/xxyzaxis/Sahur/releases/latest")
		.header("Accept", "application/vnd.github+json")
		.call()
		.map_err(|e| format!("GitHub did not answer: {e}"))?;
	let text = answer.body_mut().read_to_string().map_err(|e| format!("GitHub's answer could not be read: {e}"))?;

	let architecture = if cfg!(target_arch = "aarch64") { "arm64" } else { "x86_64" };
	let ending = if cfg!(windows) { "-windows-x86_64-setup.exe".to_string() } else { format!("-{}-{architecture}.pack", std::env::consts::OS) };

	serde_json::from_str(&text)
		.ok()
		.as_ref()
		.and_then(|answer| read(answer, &ending).or_else(|| if cfg!(target_os = "macos") { read(answer, "-macos-x86_64.pack") } else { None }))
		.ok_or_else(|| "The newest version has no download for this computer yet.".to_string())
}

pub fn download(release: &Release, to: &Path, step: &mut dyn FnMut(u64) -> bool) -> Result<(), Failure> {
	let lost = |e: &dyn std::fmt::Display| format!("The download stopped: {e}. Check your connection and try again.");
	let mut answer = agent(None).get(&release.url).call().map_err(|e| lost(&e))?;
	let mut source = answer.body_mut().with_config().limit(1 << 30).reader();
	let mut file = File::create(to).map_err(|e| format!("{} cannot be written: {e}", to.display()))?;
	let mut buffer = vec![0u8; 1 << 17];
	let mut hasher = Sha256::new();
	let mut done = 0;

	loop {
		let count = source.read(&mut buffer).map_err(|e| lost(&e))?;

		if count == 0 {
			break;
		}

		file.write_all(&buffer[..count]).map_err(|e| format!("{} cannot be written: {e}", to.display()))?;
		hasher.update(&buffer[..count]);
		done += count as u64;

		if !step(done) {
			return Err(Failure::Cancelled);
		}
	}

	let found: String = hasher.finalize().iter().map(|byte| format!("{byte:02x}")).collect();

	if found != release.digest {
		return Err(Failure::Message("The download arrived damaged. Try again.".to_string()));
	}

	Ok(())
}

#[cfg(test)]
mod tests {
	use super::*;
	use serde_json::json;

	fn answer(url: &str, digest: &str) -> Value {
		json!({ "tag_name": "v6.3.0", "assets": [
			{ "name": "Sahur.exe", "browser_download_url": "https://github.com/xxyzaxis/Sahur/releases/download/v6.3.0/Sahur.exe", "digest": format!("sha256:{}", "b".repeat(64)), "size": 5 },
			{ "name": "Sahur-6.3.0-windows-x86_64-setup.exe", "browser_download_url": url, "digest": digest, "size": 9 },
		] })
	}

	#[test]
	fn only_our_checked_setup_is_taken() {
		let good = "https://github.com/xxyzaxis/Sahur/releases/download/v6.3.0/Sahur-6.3.0-windows-x86_64-setup.exe";
		let digest = format!("sha256:{}", "a".repeat(64));
		let release = read(&answer(good, &digest), "-windows-x86_64-setup.exe").unwrap();

		assert_eq!((release.version.as_str(), release.size), ("6.3.0", 9));
		assert!(read(&answer("https://example.com/setup.exe", &digest), "-windows-x86_64-setup.exe").is_none());
		assert!(read(&answer(good, ""), "-windows-x86_64-setup.exe").is_none());
	}

	#[test]
	fn versions_are_compared_by_number() {
		assert!(is_newer("6.10.0", "6.9.2"));
		assert!(!is_newer("6.3.0", "6.3.0"));
		assert!(!is_newer("6.2.9", "6.3.0"));
	}

	#[test]
	#[ignore]
	fn the_newest_release_downloads() {
		let release = latest().unwrap();
		let to = std::env::temp_dir().join(format!("sahur-online-{}.exe", std::process::id()));
		let mut last = 0;
		let done = download(&release, &to, &mut |count| {
			last = count;
			true
		});
		let version = crate::payload::Payload::open(&to).unwrap().unwrap().version;
		let _ = std::fs::remove_file(&to);

		assert!(done.is_ok());
		assert_eq!((last, version), (release.size, release.version));
	}
}
