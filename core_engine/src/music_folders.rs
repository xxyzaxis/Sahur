use std::collections::HashSet;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

pub fn search(roots: &[PathBuf], limit: Duration) -> Vec<String> {
    let started = Instant::now();
    let mut seen = HashSet::new();
    let mut found: Vec<PathBuf> = Vec::new();
    let mut queue: std::collections::VecDeque<(PathBuf, usize)> = roots.iter().map(|root| (root.clone(), 0)).collect();

    while let Some((folder, depth)) = queue.pop_front() {
        if started.elapsed() > limit || found.len() >= 40 {
            break;
        }
        if found.iter().any(|parent| folder.starts_with(parent)) || !seen.insert(folder.clone()) {
            continue;
        }
        let Ok(entries) = std::fs::read_dir(&folder) else {
            continue;
        };

        let mut songs = 0;
        for entry in entries.flatten() {
            let Ok(kind) = entry.file_type() else {
                continue;
            };
            let name = entry.file_name().to_string_lossy().to_lowercase();
            if kind.is_dir() {
                let is_system = name.starts_with(['.', '$'])
                    || [
                        "windows", "program files", "program files (x86)", "programdata", "appdata", "node_modules", "system volume information",
                        "recovery", "perflogs", "steamapps", "library", "proc", "sys", "dev", "usr", "lib", "snap",
                    ]
                    .contains(&name.as_str());
                if !is_system && depth < 7 {
                    queue.push_back((entry.path(), depth + 1));
                }
                continue;
            }

            let is_song = Path::new(&name).extension().is_some_and(|e| ["mp3", "flac", "m4a", "opus", "ogg", "aac"].iter().any(|x| e == *x));
            if is_song && entry.metadata().is_ok_and(|m| m.len() > 700_000) {
                songs += 1;
            }
        }
        if songs >= 3 && folder.parent().is_some() {
            found.push(folder);
        }
    }

    found.iter().map(|folder| folder.to_string_lossy().into_owned()).collect()
}

#[cfg(windows)]
pub fn drives() -> Vec<PathBuf> {
    let home = std::env::var_os("USERPROFILE").map(PathBuf::from);
    home.into_iter().chain((b'C'..=b'Z').map(|letter| PathBuf::from(format!("{}:\\", letter as char))).filter(|root| root.exists())).collect()
}

#[cfg(not(windows))]
pub fn drives() -> Vec<PathBuf> {
    std::env::var_os("HOME").map(PathBuf::from).into_iter().chain([PathBuf::from("/media"), PathBuf::from("/mnt")]).collect()
}

#[cfg(all(windows, feature = "window-style"))]
pub fn known() -> Vec<String> {
    use std::os::windows::ffi::OsStringExt;
    use windows_sys::Win32::System::Com::CoTaskMemFree;
    use windows_sys::Win32::UI::Shell::{FOLDERID_Desktop, FOLDERID_Downloads, FOLDERID_Music, FOLDERID_PublicMusic, SHGetKnownFolderPath};

    [FOLDERID_Music, FOLDERID_Downloads, FOLDERID_Desktop, FOLDERID_PublicMusic]
        .iter()
        .filter_map(|id| unsafe {
            let mut text = std::ptr::null_mut();
            let answer = SHGetKnownFolderPath(id, 0, std::ptr::null_mut(), &mut text);
            let path = (answer >= 0 && !text.is_null()).then(|| {
                let length = (0..).take_while(|at| *text.add(*at) != 0).count();
                std::ffi::OsString::from_wide(std::slice::from_raw_parts(text, length)).to_string_lossy().into_owned()
            });
            CoTaskMemFree(text as _);
            path
        })
        .filter(|path| Path::new(path).is_dir())
        .collect()
}

#[cfg(not(all(windows, feature = "window-style")))]
pub fn known() -> Vec<String> {
    Vec::new()
}

#[cfg(all(windows, feature = "window-style"))]
pub fn pick() -> Option<String> {
    rfd::FileDialog::new().pick_folder().map(|folder| folder.to_string_lossy().into_owned())
}

#[cfg(not(all(windows, feature = "window-style")))]
pub fn pick() -> Option<String> {
    None
}

#[cfg(test)]
mod tests {
    #[test]
    fn folders_with_songs_are_found_and_sounds_are_not() {
        let root = std::env::temp_dir().join(format!("sahur-folders-{}", std::process::id()));
        for (folder, count, size) in [("Stuff/Albums/One", 4, 800_000), ("Stuff/Albums/One/CD2", 3, 800_000), ("Game/Sounds", 9, 5_000), ("AppData/Songs", 5, 800_000)] {
            std::fs::create_dir_all(root.join(folder)).unwrap();
            for at in 0..count {
                std::fs::write(root.join(folder).join(format!("{at}.MP3")), vec![0; size]).unwrap();
            }
        }

        let found = super::search(&[root.clone()], std::time::Duration::from_secs(5));
        std::fs::remove_dir_all(&root).unwrap();
        assert_eq!(found, vec![root.join("Stuff/Albums/One").to_string_lossy().into_owned()]);
    }
}
