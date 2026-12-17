#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod audio;
mod players;
mod desktop;
mod files;
mod recent;
mod shelf;
mod spectrum;
mod thumb;

use std::{
    sync::Once,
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
    session: u32,
    source: String,
    players: Vec<String>,
    cover: u32,
    cpu: f32,
    ram: f32,
    title: String,
    artist: String,
    playing: bool,
    seekable: bool,
    rate: f64,
    position: f64,
    sampled: f64,
    duration: f64,
    artwork: Option<Arc<String>>,
}

#[derive(Clone, Copy)]
struct Layout {
    docked: bool,
    width: f64,
    height: f64,
    radius: f64,
    pill_width: f64,
}

impl Default for Layout {
    fn default() -> Self {
        Self {
            docked: true,
            width: 256.,
            height: 46.,
            radius: 16.,
            pill_width: 0.,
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
fn snapshot(state: State<Shared>, known_cover: Option<u32>) -> Snapshot {
    let mut snap = state.lock().unwrap().clone();
    // A cover may be hundreds of KiB. Send it once, including after a reload.
    if Some(snap.cover) == known_cover {
        snap.artwork = None;
    }
    snap
}

fn read_thumbnail(props: &windows::Media::Control::GlobalSystemMediaTransportControlsSessionMediaProperties) -> Option<String> {
    let thumb = props.Thumbnail().ok()?;
    let stream = thumb.OpenReadAsync().ok()?.get().ok()?;
    let size = stream.Size().ok()?;
    if size == 0 || size > 600_000 {
        return None;
    }
    let reader = DataReader::CreateDataReader(&stream).ok()?;
    let loaded = reader.LoadAsync(size as u32).ok()?.get().ok()?;
    if u64::from(loaded) != size { return None; }
    let mut bytes = vec![0u8; loaded as usize];
    reader.ReadBytes(&mut bytes).ok()?;
    desktop::bytes_to_data_uri(&bytes)
}

fn now_seconds() -> f64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs_f64()
}

struct Apartment;
impl Drop for Apartment {
    fn drop(&mut self) {
        unsafe {
            windows::Win32::System::WinRT::RoUninitialize();
        }
    }
}
impl Apartment {
    fn initialize() -> Option<Self> {
        unsafe { RoInitialize(RO_INIT_MULTITHREADED) }
            .ok()
            .map(|_| Apartment)
    }
}

#[tauri::command]
async fn seek(state: State<'_, players::Shared>, id: u32, seconds: f64, title: String, artist: String) -> Result<bool, String> {
    let pool = state.inner().clone();
    if !seconds.is_finite() || seconds < 0. {
        return Ok(false);
    }
    tauri::async_runtime::spawn_blocking(move || -> windows::core::Result<bool> {
        let _apartment = Apartment::initialize();
        let Some(session) = players::resolve(&pool, id) else { return Ok(false) };
        let props = session.TryGetMediaPropertiesAsync()?.get()?;
        if props.Title()?.to_string() != title
            || props.Artist()?.to_string() != artist
            || !session
                .GetPlaybackInfo()?
                .Controls()?
                .IsPlaybackPositionEnabled()?
        {
            return Ok(false);
        }
        let tl = session.GetTimelineProperties()?;
        let start = tl.StartTime()?.Duration;
        let end = tl.EndTime()?.Duration;
        if end <= start {
            return Ok(false);
        }
        let target = start
            .saturating_add((seconds * 1e7).round() as i64)
            .min(end);
        session.TryChangePlaybackPositionAsync(target)?.get()
    })
    .await
    .map_err(|e| e.to_string())?
    .map_err(|e| e.to_string())
}

mod cover;
use cover::Cover;

fn track(manager: &Sessions, pool: &players::Shared, art: &mut Cover, snap: &mut Snapshot) -> windows::core::Result<()> {
    let (id, session, source, apps) = players::refresh(manager, pool)?;
    snap.source = source;
    snap.session = id;
    snap.players = apps;
    let props = session.TryGetMediaPropertiesAsync()?.get()?;
    let title = props.Title()?.to_string();
    let artist = props.Artist()?.to_string();
    let info = session.GetPlaybackInfo()?;
    let playing = info.PlaybackStatus()? == Status::Playing;
    let rate = info
        .PlaybackRate()
        .and_then(|v| v.Value())
        .ok()
        .filter(|v| v.is_finite() && *v > 0.)
        .unwrap_or(1.);
    let seekable = info
        .Controls()
        .and_then(|v| v.IsPlaybackPositionEnabled())
        .unwrap_or(false);
    let sampled = now_seconds();
    let (position, duration) = session
        .GetTimelineProperties()
        .map(|tl| {
            let start = tl.StartTime().map(|v| v.Duration).unwrap_or(0);
            let duration = tl
                .EndTime()
                .map(|v| v.Duration.saturating_sub(start))
                .unwrap_or(0)
                .max(0) as f64
                / 1e7;
            let pos = tl
                .Position()
                .map(|v| v.Duration.saturating_sub(start))
                .unwrap_or(0)
                .max(0) as f64
                / 1e7;
            let age = tl
                .LastUpdatedTime()
                .map(|v| sampled - (v.UniversalTime as f64 / 1e7 - 11644473600.))
                .unwrap_or(0.);
            let delta = if playing && age >= 0. && age <= duration {
                age * rate
            } else {
                0.
            };
            ((pos + delta).min(duration), duration)
        })
        .unwrap_or_default();

    let album = props.AlbumTitle().unwrap_or_default().to_string();
    let key = format!("{id}\0{title}\0{artist}\0{album}");
    art.update(key, std::time::Instant::now(), || read_thumbnail(&props));
    snap.title = title;
    snap.artist = artist;
    snap.playing = playing;
    snap.position = position;
    snap.duration = duration;
    snap.seekable = seekable;
    snap.rate = rate;
    snap.sampled = sampled;
    snap.cover = art.revision;
    snap.artwork = art.image.clone();
    Ok(())
}

fn sample(data: Shared, pool: players::Shared) {
    let mut sys = sysinfo::System::new();
    let _apartment = Apartment::initialize();
    let mut manager = None;
    let mut art = Cover::default();
    loop {
        sys.refresh_cpu_usage();
        sys.refresh_memory();
        let mut snap = Snapshot {
            cpu: sys.global_cpu_usage(),
            ram: 100. * sys.used_memory() as f32 / sys.total_memory().max(1) as f32,
            ..Snapshot::default()
        };
        if manager.is_none() {
            manager = Sessions::RequestAsync().and_then(|a| a.get()).ok();
        }
        if let Some(m) = &manager {
            let _ = track(m, &pool, &mut art, &mut snap);
        }
        *data.lock().unwrap() = snap;
        thread::sleep(Duration::from_millis(500));
    }
}

#[tauri::command]
fn media(action: String) {
    let key = match action.as_str() {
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
fn set_layout(
    startup: State<Startup>,
    window: WebviewWindow,
    state: State<SharedLayout>,
    width: f64,
    height: f64,
    radius: f64,
    pill_width: f64,
    docked: bool,
) {
    if !startup.shaped { return; }
    let layout = Layout {
        docked,
        width: width.clamp(120., 500.),
        height: height.clamp(36., 340.),
        radius: radius.clamp(8., 32.),
        pill_width: pill_width.clamp(0., 460.),
    };
    shape(&window, layout);
    *state.lock().unwrap() = layout;
}

// Keep Windows caption repaints outside the visible region. Match main.native in night.css.
const TOP_INSET: f64 = 64.;
// The 17px concave corners extend beyond both sides of the painted panel.
const SHOULDER: f64 = 17.;
const HOST_WIDTH: f64 = 500. + 2. * (SHOULDER + 1.);
const CENTER_X: f64 = HOST_WIDTH / 2.;

unsafe extern "system" fn borderless(
    hwnd: windows::Win32::Foundation::HWND, msg: u32,
    wp: windows::Win32::Foundation::WPARAM, lp: windows::Win32::Foundation::LPARAM,
    id: usize, _: usize,
) -> windows::Win32::Foundation::LRESULT {
    use windows::Win32::UI::{Shell::*, WindowsAndMessaging::*};
    if msg == WM_NCPAINT || msg == WM_NCACTIVATE {
        return windows::Win32::Foundation::LRESULT(1);
    }
    if msg == WM_STYLECHANGING && wp.0 as i32 == GWL_STYLE.0 && lp.0 != 0 {
        // WM_STYLECHANGING supplies a writable STYLESTRUCT for this call.
        let style = &mut *(lp.0 as *mut STYLESTRUCT);
        style.styleNew = (style.styleNew & !WS_OVERLAPPEDWINDOW.0) | WS_POPUP.0;
    } else if msg == WM_NCDESTROY {
        let _ = RemoveWindowSubclass(hwnd, Some(borderless), id);
    }
    DefSubclassProc(hwnd, msg, wp, lp)
}

// Windows can paint the native caption behind a translucent WebView even
// when the framework removes the non-client area. Clear it after showing.
fn clear_caption(w: &WebviewWindow) {
    use windows::Win32::UI::WindowsAndMessaging::*;
    let Ok(raw) = w.hwnd() else { return };
    let hwnd = windows::Win32::Foundation::HWND(raw.0);
    unsafe {
        let style = GetWindowLongW(hwnd, GWL_STYLE) as u32;
        if style & WS_CAPTION.0 != 0 {
            SetWindowLongW(hwnd, GWL_STYLE, ((style & !WS_OVERLAPPEDWINDOW.0) | WS_POPUP.0) as i32);
            let _ = SetWindowPos(hwnd, None, 0, 0, 0, 0,
                SWP_FRAMECHANGED | SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE);
        }
    }
}

fn shape(w: &WebviewWindow, l: Layout) {
    use windows::Win32::Graphics::Gdi::*;
    let (Ok(hwnd), Ok(scale)) = (w.hwnd(), w.scale_factor()) else {
        return;
    };
    let px = |v: f64| (v * scale).round() as i32;
    unsafe {
        // Leave one physical pixel for WebView antialiasing at fractional DPI.
        let region = |width: f64, y: f64, height: f64, r: f64| {
            CreateRoundRectRgn(
                px(CENTER_X - width / 2.) - 1,
                px(TOP_INSET + y) - 1,
                px(CENTER_X + width / 2.) + 2,
                px(TOP_INSET + y + height) + 2,
                px(r * 2.),
                px(r * 2.),
            )
        };
        // Put the upper arcs outside the client area when attached to the top edge.
        let extra = if l.docked { l.radius } else { 0. };
        let main = region(l.width, -extra, l.height + extra, l.radius);
        if l.docked {
            // Keep only the outward flares in the Windows hit region. Cut
            // away the transparent quarter circles with a small AA allowance.
            let top = px(TOP_INSET);
            let bottom = px(TOP_INSET + SHOULDER);
            let r = (px(SHOULDER - 1.) - 1).max(1);
            for sign in [-1., 1.] {
                let edge = px(CENTER_X + sign * l.width / 2.);
                let outer = px(CENTER_X + sign * (l.width / 2. + SHOULDER));
                let flare = CreateRectRgn(outer.min(edge) - 1, top, outer.max(edge) + 1, bottom + 1);
                let cut = CreateEllipticRgn(outer - r, bottom - r, outer + r, bottom + r);
                CombineRgn(Some(flare), Some(flare), Some(cut), RGN_DIFF);
                CombineRgn(Some(main), Some(main), Some(flare), RGN_OR);
                let _ = DeleteObject(cut.into());
                let _ = DeleteObject(flare.into());
            }
        }
        // Exclude the entire gutter, including on vertically stacked monitors.
        let viewport = CreateRectRgn(0, px(TOP_INSET), px(HOST_WIDTH), px(TOP_INSET + 350.));
        CombineRgn(Some(main), Some(main), Some(viewport), RGN_AND);
        let _ = DeleteObject(viewport.into());
        if l.pill_width > 0. {
            let lyric = region(l.pill_width, 54., 38., 19.);
            CombineRgn(Some(main), Some(main), Some(lyric), RGN_OR);
            let _ = DeleteObject(lyric.into());
        }
        if SetWindowRgn(windows::Win32::Foundation::HWND(hwnd.0), Some(main), true) == 0 {
            let _ = DeleteObject(main.into());
        }
    }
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

fn snap_to_monitor(w: &WebviewWindow, index: usize, horizontal: u32, gap: u32) -> tauri::Result<()> {
    let list = w.available_monitors()?;
    let target = list.get(index).or_else(|| list.first());
    if let Some(m) = target {
        let scale = m.scale_factor();
        let available = (m.size().width as f64 - HOST_WIDTH * scale).max(0.);
        let max_gap = (m.size().height as f64 / scale - 350.).max(0.);
        w.set_position(PhysicalPosition::new(
            m.position().x + (available * horizontal.min(100) as f64 / 100.).round() as i32,
            m.position().y + ((f64::from(gap.min(160)).min(max_gap) - TOP_INSET) * scale).round() as i32,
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
fn set_monitor(startup: State<Startup>, window: WebviewWindow, index: usize, horizontal: u32, gap: u32) -> Result<(), String> {
    if !startup.shaped { return Ok(()); }
    snap_to_monitor(&window, index, horizontal, gap).map_err(|err| err.to_string())
}

#[tauri::command]
fn pin_island(window: WebviewWindow, enabled: bool) -> Result<(), String> {
    window.set_always_on_top(enabled).map_err(|err| err.to_string())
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
                    clear_caption(&w);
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
                    clear_caption(&w);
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

// Never inherit overlay mode from saved preferences or an earlier run.
struct Startup {
    shaped: bool,
    media: Once,
}

impl Startup {
    fn connect(&self, data: Shared, pool: players::Shared) {
        self.media.call_once(|| {
            thread::spawn(move || sample(data, pool));
        });
    }
}

#[tauri::command]
fn connect_media(startup: State<Startup>, data: State<Shared>, pool: State<players::Shared>) {
    startup.connect(data.inner().clone(), pool.inner().clone());
}

fn main() {
    // Keep the lock open for the lifetime of this desktop session.
    let Ok(_instance) = std::fs::File::options().write(true).create(true).truncate(false)
        .open(std::env::temp_dir().join("app.cin.pawisland.lock")) else { return };
    if _instance.try_lock().is_err() { return; }
    let data = Shared::default();
    let pool = players::Shared::default();
    let meter = audio::Meter::default();
    let layout = SharedLayout::default();
    let files = files::SharedFiles::default();
    let hide_fullscreen = Arc::new(AtomicBool::new(true));

    let overlay = std::env::args_os().skip(1).any(|arg| arg == "--overlay");
    let framed = !overlay && std::env::args_os().skip(1).any(|arg| arg == "--windowed");
    tauri::Builder::default()
        .manage(Startup { shaped: !framed, media: Once::new() })
        .plugin(tauri_plugin_updater::Builder::new().build())
        .manage(data.clone())
        .manage(pool.clone())
        .manage(files.clone())
        .manage(meter.clone())
        .manage(layout.clone())
        .manage(hide_fullscreen.clone())
        .invoke_handler(tauri::generate_handler![
            pin_island,
            connect_media,
            audio::spectrum,
            files::shelf_list,
            files::shelf_drag,
            files::shelf_thumb,
            files::shelf_forget,
            files::recent_choose,
            files::recent_list,
            files::recent_stop,
            files::shelf_pin,
            snapshot,
            media,
            quit,
            seek,
            players::prefer_player,
            players::control_player,
            set_layout,
            set_hide_fullscreen,
            monitors,
            set_monitor,
            get_autostart,
            set_autostart
        ])
        .setup(move |app| {
            let builder = tauri::WebviewWindowBuilder::new(
                app, "main", tauri::WebviewUrl::App("index.html".into()),
            ).title("PawIsland").inner_size(if framed { 500. } else { HOST_WIDTH }, 414.).resizable(false);
            if framed {
                // Keep normal decorations, taskbar entry and close button. No
                // topmost transition, tray, window shaping, WASAPI or polling.
                builder.center().build()?;
                return Ok(());
            }
            if !overlay {
                // Taskbar and Alt+F4 stay available. No window subclass, global
                // cursor polling, audio capture or custom drop target.
                let w = builder.visible(false).transparent(true).decorations(false)
                    .shadow(false).focused(false)
                    .initialization_script("window.__PAW_ISLAND__ = true;")
                    .build()?;
                snap_to_monitor(&w, 0, 50, 0)?;
                shape(&w, Layout { width: 320., height: 46., ..Layout::default() });
                w.show()?;
                return Ok(());
            }
            let w = builder.visible(false).transparent(true).decorations(false)
                .always_on_top(true).skip_taskbar(true).shadow(false).focused(false)
                .initialization_script("window.__PAW_OVERLAY__ = true;")
                .build()?;
            files::install(&w, files.clone())?;
            let _ = snap_to_monitor(&w, 0, 50, 0);
            shape(&w, Layout::default());
            // Keep the native title bar off when the window manager reapplies styles.
            let raw = w.hwnd()?;
            unsafe {
                let _ = windows::Win32::UI::Shell::SetWindowSubclass(
                    windows::Win32::Foundation::HWND(raw.0), Some(borderless), 1, 0);
            }
            w.show()?;
            clear_caption(&w);
            let _ = setup_tray(app);

            app.state::<Startup>().connect(data, pool);
            thread::spawn(move || audio::run(meter));

            let layout_ref = layout.clone();
            let hide_fs_ref = hide_fullscreen.clone();
            thread::spawn(move || {
                let mut ignored = true;
                let mut hidden_for_fs = false;
                // Native file drags use OLE mouse capture, independent of web pointer events.
                let mut tick: u32 = 0;
                let mut last_gaze: (f64, f64, bool) = (0., 0., false);

                loop {
                    thread::sleep(Duration::from_millis(80));
                    tick = tick.wrapping_add(1);

                    // Check fullscreen app/game roughly once per second
                    if tick % 12 == 0 {
                        let should_hide =
                            hide_fs_ref.load(Ordering::Relaxed) && desktop::is_fullscreen_active();
                        if should_hide != hidden_for_fs {
                            hidden_for_fs = should_hide;
                            if hidden_for_fs {
                                let _ = w.emit("island-hover", false);
                                let _ = w.hide();
                            } else {
                                let _ = w.show();
                                clear_caption(&w);
                                let _ = w.emit("island-hover", !ignored);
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
                        let (x, y) = ((c.x - p.x as f64) / s - CENTER_X, (c.y - p.y as f64) / s - TOP_INSET);
                        let half = l.width / 2.;
                        let dx = (x.abs() - half + l.radius).max(0.);
                        let dy = if l.docked {
                            (y - l.height + l.radius).max(0.)
                        } else {
                            ((y - l.height / 2.).abs() - l.height / 2. + l.radius).max(0.)
                        };
                        // Separate 38px lyric capsule beneath the 46px compact island. The 8px gap stays click-through.
                        let px = (x.abs() - l.pill_width * 0.5 + 19.).max(0.);
                        let py = y - 73.;
                        let in_caption = l.pill_width > 0. && px * px + py * py <= 19. * 19.;
                        let outside =
                            !in_caption && (y < 0. || dx * dx + dy * dy > l.radius * l.radius);
                        if ignored != outside {
                            ignored = outside;
                            let _ = w.emit("island-hover", !outside);
                        }

                        // Soft global gaze tracking (only when cursor moves near top zone)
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
