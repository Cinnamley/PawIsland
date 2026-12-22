// Two narrow, premultiplied BGRA surfaces, owned by a single message thread.
// Input comes from the same WASAPI meter as the island. No screen readback.
use crate::audio;
use std::{sync::{Arc, Mutex}, thread, time::{Duration, Instant}};
use windows::{
    core::w,
    Win32::{
        Foundation::{COLORREF, HWND, POINT, SIZE},
        Graphics::Gdi::*,
        UI::WindowsAndMessaging::*,
    },
};

#[derive(Clone, Copy, Default, serde::Deserialize)]
pub struct Options {
    enabled: bool,
    width: u32,
    gain: u32,
    bloom: u32,
    trails: bool,
    color: [u8; 3],
}
pub type Settings = Arc<Mutex<Options>>;

#[tauri::command]
pub fn set_edges(state: tauri::State<Settings>, options: Options) {
    *state.lock().unwrap() = options;
}

#[derive(Default)]
struct Motion {
    level: f32,
    water: f32,
    trail: f32,
    phase: f32,
}
impl Motion {
    fn step(&mut self, [sub, bass, mid, high]: [f32; 4], gain: f32, dt: f32) {
        let drive = (gain * (sub.max(bass) + 0.56 * mid + 0.32 * high)).min(1.);
        let follow = |v: f32, target: f32, release: f32| {
            let tau = if target > v { 0.028 } else { release };
            target + (v - target) * (-dt / tau).exp()
        };
        self.level = follow(self.level, drive, 0.13);
        self.water = follow(self.water, (sub * gain).min(1.), 0.18);
        self.trail = self.level.max(self.trail * (-dt / 0.24).exp());
        self.phase = (self.phase + dt * (2. * self.level + 7. * self.water))
            % std::f32::consts::TAU;
    }

    fn paint(&self, pixels: &mut [u32], width: usize, right: bool, pan: f32, opt: Options) {
        let height = pixels.len() / width;
        let light = self.level;
        let tail = if opt.trails { self.trail - light } else { 0. };
        if light + tail < 0.005 { pixels.fill(0); return; }
        let center = 0.5 - 0.19 * pan * light;
        let radius = 0.115 + 0.29 * light;
        let knee = ((light - 0.32) / 0.68).max(0.);
        let bloom = knee * knee * (2. - knee) * opt.bloom.min(175) as f32 / 100.;
        let [r, g, b] = opt.color.map(|v| v as f32 / 255.);
        let rgb = if right { [0.65*r + 0.35, 0.84*g, b] } else { [0.85*r, 0.65*g + 0.35, b] };
        for (y, row) in pixels.chunks_exact_mut(width).enumerate() {
            let t = y as f32 / height as f32;
            let dy = (t - center).abs();
            let beam = (1. - (dy / radius).powi(2)).max(0.) * light;
            let wake = (1. - dy * 2.).max(0.) * tail;
            let ripple = (dy * 32. - self.phase).sin() * 0.12
                + (dy * 57. - 2. * self.phase).sin() * 0.055;
            let crest = (0.36 + ripple) * self.water * (1. - dy * 1.8).max(0.);
            let spread = 0.24 + 0.68 * light;
            for (i, pixel) in row.iter_mut().enumerate() {
                let x = (if right { width - 1 - i } else { i }) as f32 / width as f32;
                let soft = (1. - x / spread).max(0.);
                let core = (1. - x * 12.).max(0.) * beam;
                let line = (1. - (x - crest).abs() * width as f32 * 0.52).max(0.) * crest;
                let halo = (1. - (x - crest).abs() * 5.).max(0.) * crest;
                let alpha = (core * 0.64 + soft * soft * (beam * (0.45 + 0.34*bloom)
                    + wake * 0.48) + line + halo * (0.2 + 0.4*bloom)).min(0.92);
                let white = (core + line).min(1.);
                let a = (255. * alpha).round() as u32;
                let [red, green, blue] = rgb.map(|c| ((c + (1. - c) * white) * a as f32) as u32);
                *pixel = a << 24 | red << 16 | green << 8 | blue;
            }
        }
    }
}

struct Strip {
    hwnd: HWND,
    dc: HDC,
    bitmap: HBITMAP,
    old: HGDIOBJ,
    bits: *mut u32,
    size: SIZE,
    visible: bool,
}
impl Strip {
    // All handles and the DIB pointer stay on the thread which creates them.
    unsafe fn new(width: i32, height: i32) -> Option<Self> {
        let hwnd = CreateWindowExW(
            WS_EX_LAYERED | WS_EX_TRANSPARENT | WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE | WS_EX_TOPMOST,
            w!("STATIC"), w!("PawIsland Pulse"), WS_POPUP,
            0, 0, width, height, None, None, None, None,
        ).ok()?;
        let dc = CreateCompatibleDC(None);
        if dc.is_invalid() { let _ = DestroyWindow(hwnd); return None; }
        let mut info = BITMAPINFO::default();
        info.bmiHeader.biSize = std::mem::size_of::<BITMAPINFOHEADER>() as u32;
        info.bmiHeader.biWidth = width;
        info.bmiHeader.biHeight = -height;
        info.bmiHeader.biPlanes = 1;
        info.bmiHeader.biBitCount = 32;
        let mut bits = std::ptr::null_mut();
        let Ok(bitmap) = CreateDIBSection(Some(dc), &info, DIB_RGB_COLORS, &mut bits, None, 0) else {
            let _ = DeleteDC(dc);
            let _ = DestroyWindow(hwnd);
            return None;
        };
        let old = SelectObject(dc, bitmap.into());
        let strip = Self { hwnd, dc, bitmap, old, bits: bits.cast(), visible: false,
            size: SIZE { cx: width, cy: height } };
        if bits.is_null() || old.is_invalid() { return None; }
        Some(strip)
    }

    unsafe fn present(&mut self, pos: POINT, fx: &Motion, right: bool, pan: f32, opt: Options) {
        let width = self.size.cx as usize;
        let pixels = std::slice::from_raw_parts_mut(self.bits, width * self.size.cy as usize);
        fx.paint(pixels, width, right, pan, opt);
        let blend = BLENDFUNCTION { BlendOp: 0, BlendFlags: 0, SourceConstantAlpha: 210, AlphaFormat: 1 };
        if UpdateLayeredWindow(self.hwnd, None, Some(&pos), Some(&self.size), Some(self.dc),
            Some(&POINT::default()), COLORREF(0), Some(&blend), ULW_ALPHA).is_ok() {
            if !self.visible {
                let _ = ShowWindow(self.hwnd, SW_SHOWNOACTIVATE);
                self.visible = true;
            }
        } else { self.hide(); }
    }
    fn hide(&mut self) {
        if self.visible {
            unsafe { let _ = ShowWindow(self.hwnd, SW_HIDE); }
            self.visible = false;
        }
    }
}
impl Drop for Strip {
    fn drop(&mut self) {
        unsafe {
            if !self.old.is_invalid() { SelectObject(self.dc, self.old); }
            let _ = DeleteDC(self.dc);
            let _ = DeleteObject(self.bitmap.into());
            let _ = DestroyWindow(self.hwnd);
        }
    }
}

pub fn run(main: usize, meter: audio::Meter, settings: Settings) {
    let main = HWND(main as *mut _);
    let mut strips: Vec<Strip> = Vec::new();
    let mut motion = [Motion::default(), Motion::default()];
    let mut last = Instant::now();
    let mut delay = 0;
    loop {
        thread::sleep(Duration::from_millis(delay));
        delay = 48;
        unsafe {
            let mut msg = MSG::default();
            while PeekMessageW(&mut msg, None, 0, 0, PM_REMOVE).as_bool() {
                if msg.message == WM_QUIT { return; }
                DispatchMessageW(&msg);
            }
            if !IsWindow(Some(main)).as_bool() { return; }
            let opt = *settings.lock().unwrap();
            if !opt.enabled || opt.gain == 0 || !IsWindowVisible(main).as_bool() || IsIconic(main).as_bool() {
                strips.clear();
                motion = [Motion::default(), Motion::default()];
                delay = 160;
                continue;
            }
            let dt = last.elapsed().as_secs_f32().min(0.1);
            last = Instant::now();
            let frame = audio::latest(&meter).unwrap_or_default();
            for (fx, bands) in motion.iter_mut().zip(frame.stereo) {
                fx.step(bands, opt.gain.min(250) as f32 / 100., dt);
            }
            if motion.iter().all(|fx| fx.trail < 0.005) {
                for strip in &mut strips { strip.hide(); }
                continue;
            }
            let monitor = MonitorFromWindow(main, MONITOR_DEFAULTTONEAREST);
            let mut info = MONITORINFO::default();
            info.cbSize = std::mem::size_of::<MONITORINFO>() as u32;
            if !GetMonitorInfoW(monitor, &mut info).as_bool() { strips.clear(); continue; }
            let rect = info.rcMonitor;
            let height = rect.bottom - rect.top;
            let width = opt.width.clamp(12, 112) as i32;
            if height <= 0 || height > 32768 { strips.clear(); continue; }
            if strips.iter().any(|s| s.size.cx != width || s.size.cy != height) { strips.clear(); }
            if strips.is_empty() {
                if let (Some(l), Some(r)) = (Strip::new(width, height), Strip::new(width, height)) {
                    strips.extend([l, r]);
                } else { delay = 1000; continue; }
            }
            let [l, r] = [motion[0].level, motion[1].level];
            let pan = (r - l) / (l + r).max(0.035);
            for (i, strip) in strips.iter_mut().enumerate() {
                let x = if i == 0 { rect.left } else { rect.right - width };
                strip.present(POINT { x, y: rect.top }, &motion[i], i == 1, pan, opt);
            }
            delay = 16;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn unilateral_hit_and_decay_do_not_leave_pixels() {
        let opt = Options { color: [175, 193, 255], bloom: 100, trails: true, ..Options::default() };
        let mut pixels = vec![0xffffffff; 48 * 320];
        let mut fx = Motion::default();
        fx.paint(&mut pixels, 48, true, 0., opt);
        assert!(pixels.iter().all(|p| *p == 0));
        fx.step([0.9, 0., 0., 0.], 1., 0.05);
        fx.paint(&mut pixels, 48, false, -1., opt);
        assert!(pixels.chunks(48).any(|row| row[0] != 0 && row[47] == 0));
        for pixel in &pixels {
            let [b,g,r,a] = pixel.to_le_bytes();
            assert!(r <= a && g <= a && b <= a);
        }
        for _ in 0..120 { fx.step([0.; 4], 1., 0.016); }
        fx.paint(&mut pixels, 48, false, 0., opt);
        assert!(pixels.iter().all(|p| *p == 0));
    }
}
