use std::collections::HashSet;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::mpsc::Sender;
use std::sync::{Arc, Mutex};

use serde::Deserialize;
use symphonia::core::io::MediaSource;

use crate::env::Env;

use super::source::HttpSource;
use super::Event;

#[derive(Debug, Clone, PartialEq, Deserialize)]
pub struct Song {
	pub id: String,
	pub uri: String,
}

struct Kept {
	id: String,
	uri: String,
	path: PathBuf,
}

#[derive(Default)]
struct State {
	folder: PathBuf,
	wanted: Vec<Song>,
	kept: Vec<Kept>,
	busy: HashSet<String>,
	failed: HashSet<String>,
	workers: usize,
	written: usize,
	is_closed: bool,
}

impl State {
	fn next(&mut self) -> Option<(Song, PathBuf)> {
		if self.is_closed {
			return None;
		}

		let song = self
			.wanted
			.iter()
			.find(|song| {
				song.uri.starts_with("http")
					&& !self.busy.contains(&song.id)
					&& !self.failed.contains(&song.uri)
					&& !self.kept.iter().any(|kept| kept.id == song.id)
			})?
			.clone();
		self.busy.insert(song.id.clone());
		self.written += 1;
		let path = self.folder.join(format!("ahead-{}-{}", std::process::id(), self.written));
		Some((song, path))
	}

	fn is_wanted(&self, song: &Song) -> bool {
		!self.is_closed && self.wanted.contains(song)
	}
}

pub struct Ahead {
	state: Arc<Mutex<State>>,
	events: Sender<Event>,
}

impl Ahead {
	pub fn new(events: Sender<Event>) -> Self {
		Ahead {
			state: Arc::default(),
			events,
		}
	}

	pub fn keep<E: Env>(&self, folder: PathBuf, songs: Vec<Song>) {
		let Ok(mut state) = self.state.lock() else {
			return;
		};
		if state.folder != folder {
			let _ = std::fs::create_dir_all(&folder);
			for file in std::fs::read_dir(&folder).into_iter().flatten().flatten() {
				if file.file_name().to_string_lossy().starts_with("ahead-") {
					let _ = std::fs::remove_file(file.path());
				}
			}
			state.folder = folder;
		}

		let mut spare = if songs.is_empty() { 0 } else { 10 };
		let mut kept = Vec::new();
		for song in state.kept.drain(..).rev() {
			let stays = match songs.iter().find(|wanted| wanted.id == song.id) {
				Some(wanted) => wanted.uri == song.uri || Path::new(&wanted.uri) == song.path,
				None if spare > 0 => {
					spare -= 1;
					true
				}
				None => false,
			};
			if stays {
				kept.push(song);
				continue;
			}

			let _ = std::fs::remove_file(&song.path);
			let _ = self.events.send(Event::Kept {
				id: song.id,
				path: None,
			});
		}
		kept.reverse();
		state.kept = kept;
		state.wanted = songs;
		state.failed.clear();

		let waiting = state
			.wanted
			.iter()
			.filter(|song| song.uri.starts_with("http") && !state.busy.contains(&song.id))
			.filter(|song| !state.kept.iter().any(|kept| kept.id == song.id))
			.count();
		for _ in 0..waiting.min(3usize.saturating_sub(state.workers)) {
			let shared = self.state.clone();
			let events = self.events.clone();
			let started = std::thread::Builder::new()
				.name("sahur-ahead".into())
				.spawn(move || work::<E>(shared, events));
			if started.is_ok() {
				state.workers += 1;
			}
		}
	}
}

impl Drop for Ahead {
	fn drop(&mut self) {
		let Ok(mut state) = self.state.lock() else {
			return;
		};
		state.is_closed = true;
		for song in state.kept.drain(..) {
			let _ = std::fs::remove_file(song.path);
		}
	}
}

fn work<E: Env>(shared: Arc<Mutex<State>>, events: Sender<Event>) {
	loop {
		let Ok(mut state) = shared.lock() else {
			return;
		};
		let Some((song, path)) = state.next() else {
			state.workers -= 1;
			return;
		};
		drop(state);

		let written = write::<E>(&song, &path, &shared);

		let Ok(mut state) = shared.lock() else {
			return;
		};
		state.busy.remove(&song.id);
		if !matches!(written, Ok(true)) || !state.is_wanted(&song) {
			let _ = std::fs::remove_file(&path);
			if written.is_err() {
				state.failed.insert(song.uri);
			}
			continue;
		}

		let _ = events.send(Event::Kept {
			id: song.id.clone(),
			path: Some(path.to_string_lossy().into_owned()),
		});
		state.kept.push(Kept {
			id: song.id,
			uri: song.uri,
			path,
		});
	}
}

fn write<E: Env>(song: &Song, path: &Path, shared: &Mutex<State>) -> std::io::Result<bool> {
	let mut source = HttpSource::open::<E>(&song.uri).map_err(std::io::Error::other)?;
	let total = source.byte_len();
	let mut file = std::fs::File::create(path)?;
	let mut buffer = vec![0; 64 * 1024];
	let mut size = 0;
	loop {
		let read = source.read(&mut buffer)?;
		if read == 0 {
			break;
		}
		file.write_all(&buffer[..read])?;
		size += read as u64;

		let is_wanted = shared.lock().is_ok_and(|state| state.is_wanted(song));
		if !is_wanted {
			return Ok(false);
		}
	}

	if size == 0 || total.is_some_and(|total| total != size) {
		return Err(std::io::Error::other("the song arrived incomplete"));
	}
	Ok(true)
}

#[cfg(test)]
mod tests {
	use std::sync::mpsc;
	use std::time::Duration;

	use super::*;
	use crate::env::mock::{self, MockEnv};
	use crate::env::HttpResponse;

	fn song(id: &str) -> Song {
		Song {
			id: id.into(),
			uri: format!("https://cdn.test/{id}"),
		}
	}

	#[test]
	fn songs_ahead_land_on_disk_and_leave_when_nothing_is_wanted() {
		let _guard = mock::lock_and_reset();
		let folder = std::env::temp_dir().join(format!("sahur-ahead-{}", std::process::id()));
		std::fs::create_dir_all(&folder).unwrap();
		std::fs::write(folder.join("ahead-1-1"), b"left over").unwrap();
		std::fs::write(folder.join("other"), b"not ours").unwrap();
		let songs: Vec<Song> = (0..12).map(|n| song(&format!("song{n}"))).collect();
		for song in &songs {
			mock::on_url(song.uri.clone(), HttpResponse::ok(song.id.repeat(50_000).into_bytes()));
		}

		let (events, received) = mpsc::channel();
		let ahead = Ahead::new(events);
		let mut asked = songs.clone();
		asked.push(song("missing"));
		ahead.keep::<MockEnv>(folder.clone(), asked);
		for _ in 0..songs.len() {
			let Event::Kept { id, path: Some(path) } = received.recv_timeout(Duration::from_secs(10)).unwrap() else {
				panic!("a song was not kept");
			};
			assert_eq!(std::fs::read(path).unwrap(), id.repeat(50_000).into_bytes());
		}
		assert!(!folder.join("ahead-1-1").exists());

		ahead.keep::<MockEnv>(folder.clone(), Vec::new());
		for _ in 0..songs.len() {
			let event = received.recv_timeout(Duration::from_secs(10)).unwrap();
			assert!(matches!(event, Event::Kept { path: None, .. }));
		}
		drop(ahead);
		std::thread::sleep(Duration::from_millis(200));
		let left: Vec<_> = std::fs::read_dir(&folder).unwrap().flatten().map(|f| f.file_name()).collect();
		assert_eq!(left, ["other"]);
		std::fs::remove_dir_all(folder).unwrap();
	}
}
