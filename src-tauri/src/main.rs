#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod audio;
mod spectrum;
use std::{
    sync::{Arc, Mutex},
    thread,
    time::Duration,
};
use tauri::{Manager, PhysicalPosition, State};
use windows::{
    Media::Control::{
        GlobalSystemMediaTransportControlsSessionManager as Sessions,
        GlobalSystemMediaTransportControlsSessionPlaybackStatus as Status,
    },
    Win32::{
        System::WinRT::{RoInitialize, RO_INIT_MULTITHREADED},
        UI::Input::KeyboardAndMouse::*,
    },
};

#[derive(Clone, Default, serde::Serialize)]
struct Snapshot {
    cpu: f32,
    ram: f32,
    title: String,
    artist: String,
    playing: bool,
}
type Shared = Arc<Mutex<Snapshot>>;
#[tauri::command]
fn snapshot(state: State<Shared>) -> Snapshot {
    state.lock().unwrap().clone()
}
fn track(manager: &Sessions) -> windows::core::Result<(String, String, bool)> {
    let session = manager.GetCurrentSession()?;
    let props = session.TryGetMediaPropertiesAsync()?.get()?;
    Ok((
        props.Title()?.to_string(),
        props.Artist()?.to_string(),
        session.GetPlaybackInfo()?.PlaybackStatus()? == Status::Playing,
    ))
}
fn sample(data: Shared) {
    let mut sys = sysinfo::System::new();
    unsafe {
        let _ = RoInitialize(RO_INIT_MULTITHREADED);
    }
    let manager = Sessions::RequestAsync().and_then(|a| a.get()).ok();
    loop {
        sys.refresh_cpu_usage();
        sys.refresh_memory();
        let (title, artist, playing) = manager
            .as_ref()
            .and_then(|m| track(m).ok())
            .unwrap_or_default();
        *data.lock().unwrap() = Snapshot {
            cpu: sys.global_cpu_usage(),
            ram: 100. * sys.used_memory() as f32 / sys.total_memory().max(1) as f32,
            title,
            artist,
            playing,
        };
        thread::sleep(Duration::from_millis(1300));
    }
}
#[tauri::command]
fn media(action: String) {
    let key = match action.as_str() {
        "play" => VK_MEDIA_PLAY_PAUSE,
        "prev" => VK_MEDIA_PREV_TRACK,
        "next" => VK_MEDIA_NEXT_TRACK,
        "up" => VK_VOLUME_UP,
        "down" => VK_VOLUME_DOWN,
        "mute" => VK_VOLUME_MUTE,
        _ => return,
    };
    unsafe {
        keybd_event(key.0 as u8, 0, KEYEVENTF_EXTENDEDKEY, 0);
        keybd_event(key.0 as u8, 0, KEYEVENTF_EXTENDEDKEY | KEYEVENTF_KEYUP, 0);
    }
}
#[tauri::command]
fn quit(app: tauri::AppHandle) {
    app.exit(0)
}
#[tauri::command]
fn expanded(state: State<Arc<std::sync::atomic::AtomicBool>>, open: bool) {
    state.store(open, std::sync::atomic::Ordering::Relaxed);
}
fn main() {
    let data = Shared::default();
    let meter = audio::Meter::default();
    let open = Arc::new(std::sync::atomic::AtomicBool::new(false));
    tauri::Builder::default()
        .manage(data.clone())
        .manage(meter.clone())
        .manage(open.clone())
        .invoke_handler(tauri::generate_handler![
            audio::spectrum,
            snapshot,
            media,
            quit,
            expanded
        ])
        .setup(move |app| {
            let w = app.get_webview_window("main").unwrap();
            if let Some(m) = w.primary_monitor()? {
                w.set_position(PhysicalPosition::new(
                    m.position().x + (m.size().width as i32 - w.outer_size()?.width as i32) / 2,
                    m.position().y,
                ))?;
            }
            w.set_ignore_cursor_events(true)?;
            w.show()?;
            thread::spawn(move || sample(data));
            thread::spawn(move || audio::run(meter));
            thread::spawn(move || {
                let mut ignored = true;
                loop {
                    thread::sleep(Duration::from_millis(32));
                    if let (Ok(c), Ok(p), Ok(s)) =
                        (w.cursor_position(), w.inner_position(), w.scale_factor())
                    {
                        let (x, y) = ((c.x - p.x as f64) / s - 250., (c.y - p.y as f64) / s);
                        let (half, h, r): (f64, f64, f64) =
                            if open.load(std::sync::atomic::Ordering::Relaxed) {
                                (220., 196., 24.)
                            } else {
                                (126., 46., 16.)
                            };
                        let dx = (x.abs() - half + r).max(0.);
                        let dy = (y - h + r).max(0.);
                        let outside = y < 0. || dx * dx + dy * dy > r * r;
                        if ignored != outside && w.set_ignore_cursor_events(outside).is_ok() {
                            ignored = outside;
                        }
                    }
                }
            });
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("PawIsland startup");
}
