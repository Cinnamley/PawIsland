// The shelf owns path references only. There are no filesystem mutation operations.
use std::path::{Path, PathBuf};

#[derive(Default)]
pub struct Shelf {
    pub paths: Vec<PathBuf>,
    pub revision: u64,
}

impl Shelf {
    pub fn add(&mut self, files: Vec<PathBuf>) -> usize {
        let before = self.paths.len();
        let mut fresh = Vec::new();
        let mut seen: std::collections::HashSet<_> = self.paths.iter().cloned().collect();
        for p in files {
            if p.is_absolute() && p.to_str().is_some() && p.is_file() && seen.insert(p.clone()) {
                fresh.push(p);
            }
        }
        if !fresh.is_empty() {
            self.paths.splice(0..0, fresh);
            self.revision += 1;
        }
        self.paths.len() - before
    }
    pub fn forget(&mut self, path: &Path) {
        self.paths.retain(|p| p != path);
        self.revision += 1;
    }
    pub fn lookup(&self, path: &Path) -> Option<PathBuf> {
        self.paths.iter().find(|p| p.as_path() == path).cloned()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn multiple_files_and_forget_only_change_references() {
        let dir = std::env::temp_dir().join(format!("paw-shelf-{}", std::process::id()));
        std::fs::create_dir(&dir).unwrap();
        let a = dir.join("mèo trắng 🐾.txt");
        let b = dir.join("thứ hai.txt");
        std::fs::write(&a, b"alpha").unwrap();
        std::fs::write(&b, b"beta").unwrap();
        let mut s = Shelf::default();
        assert_eq!(
            s.add(vec![
                a.clone(),
                b.clone(),
                a.clone(),
                dir.clone(),
                dir.join("missing")
            ]),
            2
        );
        assert_eq!(s.add(vec![b.clone()]), 0);
        assert_eq!(s.lookup(&a), Some(a.clone()));
        assert_eq!(s.lookup(&dir), None);
        s.forget(&a);
        assert_eq!(s.lookup(&a), None);
        assert_eq!(s.paths, vec![b.clone()]);
        assert_eq!(std::fs::read(&a).unwrap(), b"alpha");
        assert_eq!(std::fs::read(&b).unwrap(), b"beta");
        assert_eq!(dir.read_dir().unwrap().count(), 2);
        std::fs::remove_dir_all(dir).unwrap();
    }
}
