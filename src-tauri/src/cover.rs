use std::{sync::Arc, time::{Duration, Instant}};

#[derive(Default)]
pub(super) struct Cover {
    key: String,
    pub(super) revision: u32,
    pub(super) image: Option<Arc<String>>,
    previous: Option<Arc<String>>,
    changed: Option<Instant>,
    next: Option<Instant>,
}

impl Cover {
    pub(super) fn update(&mut self, key: String, now: Instant, read: impl FnOnce() -> Option<String>) {
        let switched = self.key != key;
        if switched {
            self.key = key;
            self.changed = Some(now);
            if self.image.is_some() {
                self.previous = self.image.take();
            }
        } else if self.next.is_some_and(|next| now < next) {
            return;
        }

        // Windows can publish the new title before replacing the old thumbnail.
        // Allow genuinely shared album art after a short settling period.
        let age = now.duration_since(self.changed.unwrap_or(now)).as_millis();
        let mut dirty = switched;
        if let Some(candidate) = read() {
            let stale = age < 2000 && self.previous.as_deref() == Some(&candidate);
            if !stale && self.image.as_deref() != Some(&candidate) {
                self.image = Some(Arc::new(candidate));
                dirty = true;
            }
        }
        if age >= 2000 {
            self.previous = None;
        }
        if dirty {
            self.revision = self.revision.wrapping_add(1).max(1);
        }
        // Recheck even successful reads, without sending unchanged data to the UI.
        let delay = match age {
            0..=1999 => 500,
            2000..=7999 => 2000,
            _ if self.image.is_none() => 8000,
            _ => 30000,
        };
        self.next = Some(now + Duration::from_millis(delay));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn delayed_cover_survives_rapid_skips_and_read_errors() {
        let mut art = Cover::default();
        let t = Instant::now();
        art.update("A".into(), t, || Some("old".into()));
        let initial = art.revision;
        art.update("B".into(), t, || Some("old".into()));
        assert!(art.image.is_none());
        assert_ne!(initial, art.revision);
        art.update("C".into(), t, || None);
        art.update("C".into(), t + Duration::from_millis(500), || Some("old".into()));
        assert!(art.image.is_none());
        art.update("C".into(), t + Duration::from_secs(1), || Some("new".into()));
        let revision = art.revision;
        art.update("C".into(), t + Duration::from_secs(2), || None);
        assert_eq!(art.image.as_ref().unwrap().as_str(), "new");
        assert_eq!(revision, art.revision);
    }

    #[test]
    fn shared_album_and_late_replacement() {
        let mut art = Cover::default();
        let t = Instant::now();
        art.update("A".into(), t, || Some("album".into()));
        art.update("B".into(), t, || Some("album".into()));
        art.update("B".into(), t + Duration::from_secs(2), || Some("album".into()));
        assert_eq!(art.image.as_ref().unwrap().as_str(), "album");
        let revision = art.revision;
        art.update("B".into(), t + Duration::from_secs(3), || panic!("early read"));
        art.update("B".into(), t + Duration::from_secs(4), || Some("album".into()));
        assert_eq!(revision, art.revision);
        art.update("B".into(), t + Duration::from_secs(6), || Some("late".into()));
        assert_ne!(revision, art.revision);
        assert_eq!(art.image.as_ref().unwrap().as_str(), "late");
    }
}
