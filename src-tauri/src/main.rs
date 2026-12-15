#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod audio;
mod desktop;
mod spectrum;

use std::{
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc, Mutex,
    },
    thread,
    time::Duration,
};
use tauri::{
    menu::{Menu, MenuItem},
    tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent},
    Emitter, Manager, PhysicalPosition, State, WebviewWindow,
};
use windows::{
    Media::Control::{
        GlobalSystemMediaTransportControlsSession as MediaSession,
        GlobalSystemMediaTransportControlsSessionManager as Sessions,
        GlobalSystemMediaTransportControlsSessionPlaybackStatus as Status,
    },
    Storage::Streams::DataReader,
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
    position: f64,
    duration: f64,
    artwork: Option<String>,
}

#[derive(Clone, Copy)]
struct Layout {
    width: f64,
    height: f64,
    radius: f64,
}

impl Default for Layout {
    fn default() -> Self {
        Self {
            width: 256.,
            height: 46.,
            radius: 16.,
        }
    }
}

#[derive(Clone, serde::Serialize)]
struct MonitorInfo {
    index: usize,
    name: String,
    primary: bool,
}

type Shared = Arc<Mutex<Snapshot>>;
type SharedLayout = Arc<Mutex<Layout>>;

#[tauri::command]
fn snapshot(state: State<Shared>) -> Snapshot {
    state.lock().unwrap().clone()
}

fn read_thumbnail(session: &MediaSession) -> Option<String> {
    let props = session.TryGetMediaPropertiesAsync().ok()?.get().ok()?;
    let thumb = props.Thumbnail().ok()?;
    let stream = thumb.OpenReadAsync().ok()?.get().ok()?;
    let size = stream.Size().ok()?;
    if size == 0 || size > 600_000 {
        return None;
    }
    let reader = DataReader::CreateDataReader(&stream).ok()?;
    let loaded = reader.LoadAsync(size as u32).ok()?.get().ok()?;
    let mut bytes = vec![0u8; loaded as usize];
    reader.ReadBytes(&mut bytes).ok()?;
    desktop::bytes_to_data_uri(&bytes)
}

fn read_timeline(session: &MediaSession) -> (f64, f64) {
    let Ok(tl) = session.GetTimelineProperties() else {
        return (0., 0.);
    };
    let pos = tl.Position().map(|t| t.Duration as f64 / 10_000_000.).unwrap_or(0.);
    let end = tl.EndTime().map(|t| t.Duration as f64 / 10_000_000.).unwrap_or(0.);
    (pos.max(0.), end.max(0.))
}

fn track(
    manager: &Sessions,
    last_key: &mut String,
    last_art: &mut Option<String>,
) -> windows::core::Result<(String, String, bool, f64, f64, Option<String>)> {
    let session = manager.GetCurrentSession()?;
    let props = session.TryGetMediaPropertiesAsync()?.get()?;
    let title = props.Title()?.to_string();
    let artist = props.Artist()?.to_string();
    let playing = session.GetPlaybackInfo()?.PlaybackStatus()? == Status::Playing;
    let (position, duration) = read_timeline(&session);

    let key = format!("{title}\0{artist}");
    if *last_key != key {
        *last_key = key;
        *last_art = read_thumbnail(&session);
    }

    Ok((title, artist, playing, position, duration, last_art.clone()))
}

fn sample(data: Shared) {
    let mut sys = sysinfo::System::new();
    unsafe {
        let _ = RoInitialize(RO_INIT_MULTITHREADED);
    }
    let manager = Sessions::RequestAsync().and_then(|a| a.get()).ok();
    let mut last_key = String::new();
    let mut last_art: Option<String> = None;

    loop {
        sys.refresh_cpu_usage();
        sys.refresh_memory();
        let (title, artist, playing, position, duration, artwork) = manager
            .as_ref()
            .and_then(|m| track(m, &mut last_key, &mut last_art).ok())
            .unwrap_or_default();

        *data.lock().unwrap() = Snapshot {
            cpu: sys.global_cpu_usage(),
            ram: 100. * sys.used_memory() as f32 / sys.total_memory().max(1) as f32,
            title,
            artist,
            playing,
            position,
            duration,
            artwork,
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
fn set_layout(state: State<SharedLayout>, width: f64, height: f64, radius: f64) {
    *state.lock().unwrap() = Layout {
        width: width.clamp(120., 500.),
        height: height.clamp(36., 340.),
        radius: radius.clamp(8., 32.),
    };
}

#[tauri::command]
fn set_hide_fullscreen(state: State<Arc<AtomicBool>>, enabled: bool) {
    state.store(enabled, Ordering::Relaxed);
}

#[tauri::command]
fn get_autostart() -> bool {
    desktop::get_autostart()
}

#[tauri::command]
fn set_autostart(enabled: bool) -> Result<bool, String> {
    desktop::set_autostart(enabled)
}

fn snap_to_monitor(w: &WebviewWindow, index: usize) -> tauri::Result<()> {
    let list = w.available_monitors()?;
    let target = list.get(index).or_else(|| list.first());
    if let Some(m) = target {
        w.set_position(PhysicalPosition::new(
            m.position().x + (m.size().width as i32 - w.outer_size()?.width as i32) / 2,
            m.position().y,
        ))?;
    }
    Ok(())
}

#[tauri::command]
fn monitors(window: WebviewWindow) -> Vec<MonitorInfo> {
    let primary_pos = window
        .primary_monitor()
        .ok()
        .flatten()
        .map(|m| *m.position());
    window
        .available_monitors()
        .unwrap_or_default()
        .into_iter()
        .enumerate()
        .map(|(index, m)| {
            let is_primary = primary_pos.is_some_and(|p| p == *m.position());
            let label = if is_primary {
                format!("Màn {} (Chính)", index + 1)
            } else {
                format!("Màn {}", index + 1)
            };
            MonitorInfo {
                index,
                name: label,
                primary: is_primary,
            }
        })
        .collect()
}

#[tauri::command]
fn set_monitor(window: WebviewWindow, index: usize) {
    let _ = snap_to_monitor(&window, index);
}

fn setup_tray(app: &tauri::App) -> tauri::Result<()> {
    let toggle = MenuItem::with_id(app, "toggle", "Mở / Thu gọn", true, None::<&str>)?;
    let focus = MenuItem::with_id(app, "focus", "Tập trung yên tĩnh", true, None::<&str>)?;
    let settings = MenuItem::with_id(app, "settings", "Tuỳ chỉnh", true, None::<&str>)?;
    let quit_item = MenuItem::with_id(app, "quit", "Thoát PawIsland", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&toggle, &focus, &settings, &quit_item])?;

    let mut builder = TrayIconBuilder::new()
        .menu(&menu)
        .tooltip("PawIsland")
        .on_menu_event(|app, event| match event.id.as_ref() {
            "quit" => app.exit(0),
            id @ ("toggle" | "focus" | "settings") => {
                if let Some(w) = app.get_webview_window("main") {
                    let _ = w.show();
                    let _ = w.emit("tray-action", id);
                }
            }
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                let app = tray.app_handle();
                if let Some(w) = app.get_webview_window("main") {
                    let _ = w.show();
                    let _ = w.emit("tray-action", "toggle");
                }
            }
        });

    if let Some(icon) = app.default_window_icon() {
        builder = builder.icon(icon.clone());
    }
    builder.build(app)?;
    Ok(())
}

fn main() {
    let data = Shared::default();
    let meter = audio::Meter::default();
    let layout = SharedLayout::default();
    let hide_fullscreen = Arc::new(AtomicBool::new(true));

    tauri::Builder::default()
        .manage(data.clone())
        .manage(meter.clone())
        .manage(layout.clone())
        .manage(hide_fullscreen.clone())
        .invoke_handler(tauri::generate_handler![
            audio::spectrum,
            snapshot,
            media,
            quit,
            set_layout,
            set_hide_fullscreen,
            monitors,
            set_monitor,
            get_autostart,
            set_autostart
        ])
        .setup(move |app| {
            let w = app.get_webview_window("main").unwrap();
            let _ = snap_to_monitor(&w, 0);
            w.set_ignore_cursor_events(true)?;
            w.show()?;
            let _ = setup_tray(app);

            thread::spawn(move || sample(data));
            thread::spawn(move || audio::run(meter));

            let layout_ref = layout.clone();
            let hide_fs_ref = hide_fullscreen.clone();
            thread::spawn(move || {
                let mut ignored = true;
                let mut hidden_for_fs = false;
                let mut tick: u32 = 0;
                let mut last_gaze: (f64, f64, bool) = (0., 0., false);

                loop {
                    thread::sleep(Duration::from_millis(32));
                    tick = tick.wrapping_add(1);

                    // Check fullscreen app/game roughly every ~380ms
                    if tick % 12 == 0 {
                        let should_hide =
                            hide_fs_ref.load(Ordering::Relaxed) && desktop::is_fullscreen_active();
                        if should_hide != hidden_for_fs {
                            hidden_for_fs = should_hide;
                            if hidden_for_fs {
                                let _ = w.hide();
                            } else {
                                let _ = w.show();
                            }
                        }
                    }

                    if hidden_for_fs {
                        continue;
                    }

                    if let (Ok(c), Ok(p), Ok(s)) =
                        (w.cursor_position(), w.inner_position(), w.scale_factor())
                    {
                        let l = *layout_ref.lock().unwrap();
                        let (x, y) = ((c.x - p.x as f64) / s - 250., (c.y - p.y as f64) / s);
                        let half = l.width / 2.;
                        let dx = (x.abs() - half + l.radius).max(0.);
                        let dy = (y - l.height + l.radius).max(0.);
                        let outside = y < 0. || dx * dx + dy * dy > l.radius * l.radius;
                        if ignored != outside && w.set_ignore_cursor_events(outside).is_ok() {
                            ignored = outside;
                        }

                        // Soft global gaze tracking (~16Hz when cursor moves near top zone)
                        if tick % 2 == 0 {
                            let active = y >= -12. && y <= 460. && x.abs() <= 720.;
                            let gx = if active {
                                (x / 460.).clamp(-1., 1.)
                            } else {
                                0.
                            };
                            let gy = if active {
                                ((y - 90.) / 300.).clamp(-1., 1.)
                            } else {
                                0.
                            };
                            let moved = active != last_gaze.2
                                || (gx - last_gaze.0).abs() > 0.03
                                || (gy - last_gaze.1).abs() > 0.03;
                            if moved {
                                last_gaze = (gx, gy, active);
                                let _ = w.emit("gaze", (gx, gy, active));
                            }
                        }
                    }
                }
            });
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("PawIsland startup");
}
