// Keep the exact Windows session behind each control, even when the foreground
// player changes. SourceAppUserModelId is a preference, not a session identity.
use super::{Apartment, MediaSession, Sessions, Status};
use std::sync::{Arc, Mutex};
use tauri::State;

#[derive(Default)]
pub struct Players {
    next: u32,
    active: Vec<(u32, MediaSession)>,
    preferred: String,
}
pub type Shared = Arc<Mutex<Players>>;

#[tauri::command]
pub fn prefer_player(state: State<Shared>, source: String) {
    state.lock().unwrap().preferred = source;
}

fn choose(sources: &[String], preferred: &str, current: Option<usize>) -> Option<usize> {
    let current = current.filter(|i| *i < sources.len());
    if !preferred.is_empty() {
        if current.is_some_and(|i| sources[i] == preferred) {
            return current;
        }
        if let Some(i) = sources.iter().position(|s| s == preferred) {
            return Some(i);
        }
    }
    current.or_else(|| (!sources.is_empty()).then_some(0))
}

pub fn refresh(manager: &Sessions, pool: &Shared) -> windows::core::Result<(u32, MediaSession, String, Vec<String>)> {
    let current = manager.GetCurrentSession().ok();
    let sessions = manager.GetSessions()?;
    let mut list = Vec::new();
    let mut sources = Vec::new();
    for i in 0..sessions.Size()? {
        if let Ok(session) = sessions.GetAt(i) {
            sources.push(session.SourceAppUserModelId().unwrap_or_default().to_string());
            list.push(session);
        }
    }
    let primary = current.as_ref().and_then(|c| list.iter().position(|s| s == c));
    let mut book = pool.lock().unwrap();
    let previous = std::mem::take(&mut book.active);
    for session in list {
        let id = match previous.iter().find(|(_, old)| *old == session) {
            Some((id, _)) => *id,
            None => {
                book.next = book.next.wrapping_add(1).max(1);
                book.next
            }
        };
        book.active.push((id, session));
    }
    let index = choose(&sources, &book.preferred, primary)
        .ok_or_else(|| windows::core::Error::from(windows::Win32::Foundation::E_FAIL))?;
    let (id, session) = &book.active[index];
    let source = sources[index].clone();
    sources.sort();
    sources.dedup();
    sources.retain(|name| !name.is_empty());
    Ok((*id, session.clone(), source, sources))
}

pub fn resolve(pool: &Shared, id: u32) -> Option<MediaSession> {
    pool.lock().unwrap().active.iter()
        .find(|(token, _)| *token == id).map(|(_, session)| session.clone())
}

#[tauri::command]
pub async fn control_player(state: State<'_, Shared>, id: u32, action: String) -> Result<bool, String> {
    let pool = state.inner().clone();
    tauri::async_runtime::spawn_blocking(move || -> windows::core::Result<bool> {
        let _apartment = Apartment::initialize();
        let Some(session) = resolve(&pool, id) else { return Ok(false) };
        match action.as_str() {
            "play" => session.TryTogglePlayPauseAsync()?.get(),
            "prev" => session.TrySkipPreviousAsync()?.get(),
            "next" => session.TrySkipNextAsync()?.get(),
            "pause" => {
                if session.GetPlaybackInfo()?.PlaybackStatus()? != Status::Playing { return Ok(true) }
                session.TryPauseAsync()?.get()
            }
            _ => Ok(false),
        }
    }).await.map_err(|e| e.to_string())?.map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn respects_preference_and_falls_back_after_close() {
        let apps = vec!["Music".into(), "Video".into(), "Music".into()];
        assert_eq!(choose(&apps, "", Some(1)), Some(1));
        assert_eq!(choose(&apps, "Music", Some(1)), Some(0));
        assert_eq!(choose(&apps, "Music", Some(2)), Some(2));
        assert_eq!(choose(&apps, "Closed", Some(1)), Some(1));
        assert_eq!(choose(&apps, "", None), Some(0));
        assert_eq!(choose(&[], "Music", Some(1)), None);
    }
}
