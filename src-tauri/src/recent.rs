// The picker is the only source for the directory. No default path or disk state.
use std::{
    cmp::Reverse,
    collections::BinaryHeap,
    fs, io,
    path::{Path, PathBuf},
    time::SystemTime,
};

#[derive(Default)]
pub struct Recent {
    pub root: Option<PathBuf>,
    pub paths: Vec<PathBuf>,
    pub generation: u64,
}

impl Recent {
    pub fn select(&mut self, root: Option<PathBuf>) {
        self.generation += 1;
        self.paths.clear();
        self.root = root;
    }
    pub fn apply(&mut self, generation: u64, paths: Vec<PathBuf>) {
        if self.root.is_some() && self.generation == generation {
            self.paths = paths;
        }
    }
    pub fn lookup(&self, path: &Path) -> Option<PathBuf> {
        self.paths.iter().find(|p| p.as_path() == path).cloned()
    }
}

fn media(p: &Path) -> bool {
    matches!(
        p.extension()
            .and_then(|s| s.to_str())
            .unwrap_or_default()
            .to_ascii_lowercase()
            .as_str(),
        "jpg"
            | "jpeg"
            | "png"
            | "gif"
            | "webp"
            | "bmp"
            | "ico"
            | "avif"
            | "heic"
            | "heif"
            | "tif"
            | "tiff"
            | "mp4"
            | "m4v"
            | "mov"
            | "avi"
            | "mkv"
            | "wmv"
            | "webm"
            | "mpeg"
            | "mpg"
            | "flv"
            | "mp3"
            | "aac"
            | "m4a"
            | "ogg"
            | "wav"
            | "flac"
            | "opus"
            | "wma"
            | "aiff"
            | "alac"
    )
}
fn link(m: &fs::Metadata) -> bool {
    #[cfg(windows)]
    {
        use std::os::windows::fs::MetadataExt;
        if m.file_attributes() & 0x400 != 0 {
            return true;
        } // junction or other reparse point
    }
    m.is_symlink()
}
pub fn validate(root: &Path) -> io::Result<()> {
    let m = fs::symlink_metadata(root)?;
    if !root.is_absolute()
        || root.parent().is_none()
        || root.to_str().is_none()
        || !m.is_dir()
        || link(&m)
    {
        return Err(io::Error::from(io::ErrorKind::InvalidInput));
    }
    Ok(())
}
// Enumerate one directory, without opening or decoding any media. Keep only the newest 30.
pub fn scan(root: &Path) -> io::Result<Vec<PathBuf>> {
    validate(root)?;
    let mut latest = BinaryHeap::new();
    for ent in fs::read_dir(root)?.flatten() {
        let p = ent.path();
        if !media(&p) || p.to_str().is_none() {
            continue;
        }
        let Ok(meta) = ent.metadata() else { continue };
        if !meta.is_file() || link(&meta) {
            continue;
        }
        let stamp = meta
            .modified()
            .ok()
            .max(meta.created().ok())
            .unwrap_or(SystemTime::UNIX_EPOCH);
        latest.push(Reverse((stamp, p)));
        if latest.len() > 30 {
            latest.pop();
        }
    }
    Ok(latest
        .into_sorted_vec()
        .into_iter()
        .map(|Reverse((_, p))| p)
        .collect())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn off_and_stale_refresh() {
        let mut r = Recent::default();
        assert!(r.root.is_none());
        r.select(Some("folder".into()));
        let g = r.generation;
        r.apply(g, vec!["a.jpg".into()]);
        assert!(r.lookup(Path::new("a.jpg")).is_some());
        r.select(None);
        r.apply(g, vec!["a.jpg".into()]);
        assert!(r.root.is_none() && r.paths.is_empty());
        r.select(Some("other".into()));
        r.apply(g, vec!["b.jpg".into()]);
        assert!(r.paths.is_empty());
    }
    #[test]
    fn scoped_media_changes() {
        let dir = std::env::temp_dir().join(format!("paw-media-{}", std::process::id()));
        let chosen = dir.join("chọn");
        fs::create_dir_all(chosen.join("nested")).unwrap();
        for f in [
            "video.MP4",
            "pic.png",
            "nested/private.jpg",
            "note.txt",
            "../other.mp3",
            "x.jpg.exe",
        ] {
            fs::write(chosen.join(f), b"test").unwrap();
        }
        #[cfg(unix)]
        {
            std::os::unix::fs::symlink(dir.join("other.mp3"), chosen.join("shortcut.mp3")).unwrap();
            std::os::unix::fs::symlink(&chosen, dir.join("link")).unwrap();
            assert!(scan(&dir.join("link")).is_err());
            assert!(scan(Path::new("/")).is_err());
        }
        let a = scan(&chosen).unwrap();
        assert!(
            a.len() == 2
                && a.contains(&chosen.join("pic.png"))
                && a.contains(&chosen.join("video.MP4"))
        );
        std::thread::sleep(std::time::Duration::from_millis(40));
        let song = chosen.join("mới.flac");
        fs::write(&song, b"song").unwrap();
        assert_eq!(scan(&chosen).unwrap()[0], song);
        fs::remove_file(&song).unwrap();
        assert_eq!(scan(&chosen).unwrap(), a);
        for n in 0..50 {
            fs::write(chosen.join(format!("{}.jpg", n)), b"a").unwrap();
        }
        assert_eq!(scan(&chosen).unwrap().len(), 30);
        fs::remove_dir_all(dir).unwrap();
    }
}
