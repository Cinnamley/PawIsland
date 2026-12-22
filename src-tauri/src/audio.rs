use crate::spectrum::{Analyzer, Frame};
use cpal::{
    platform::WasapiHost,
    traits::{DeviceTrait, HostTrait, StreamTrait},
    SampleFormat,
};
use std::{
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc, Mutex,
    },
    thread,
    time::{Duration, Instant},
};
#[derive(Default)]
pub struct Reading {
    last: Option<Instant>,
    frame: Frame,
    connected: bool,
}
pub type Meter = Arc<Mutex<Reading>>;
pub fn latest(meter: &Meter) -> Option<Frame> {
    let data = meter.lock().unwrap();
    if !data.connected { return None; }
    Some(if data.last.is_some_and(|t| t.elapsed() < Duration::from_millis(160)) {
        data.frame
    } else {
        Frame::default()
    })
}
#[tauri::command]
pub fn spectrum(state: tauri::State<Meter>) -> Option<Frame> {
    latest(state.inner())
}
pub fn run(meter: Meter) {
    loop {
        let _ = listen(&meter);
        *meter.lock().unwrap() = Reading::default();
        thread::sleep(Duration::from_millis(900));
    }
}
fn listen(meter: &Meter) -> Result<(), Box<dyn std::error::Error>> {
    let host = WasapiHost::new()?;
    // A render endpoint as input selects WASAPI loopback. Never fall back to mic.
    let output = host.default_output_device().ok_or("no output")?;
    let config = output.default_output_config()?;
    let channels = config.channels() as usize;
    let mut analyzer = Analyzer::new(config.sample_rate().0);
    let shared = meter.clone();
    let failed = Arc::new(AtomicBool::new(false));
    let flag = failed.clone();
    let stream = output.build_input_stream_raw(
        &config.config(),
        config.sample_format(),
        move |data, _| {
            let mut feed = |l: f32, r: f32| {
                if let Some(frame) = analyzer.push(l, r) {
                    if let Ok(mut m) = shared.try_lock() {
                        m.frame = frame;
                        m.last = Some(Instant::now());
                    }
                }
            };
            macro_rules! consume {
                ($t:ty,$scale:expr) => {
                    if let Some(buf) = data.as_slice::<$t>() {
                        for frame in buf.chunks_exact(channels) {
                            let mut lr = [0f32; 2];
                            for (i, &sample) in frame.iter().enumerate() {
                                let x = sample as f32 / $scale;
                                // In standard 5.1/7.1 layouts centre and LFE are shared.
                                if channels >= 6 && (i == 2 || i == 3) {
                                    lr[0] += x * 0.70710677;
                                    lr[1] += x * 0.70710677;
                                } else {
                                    lr[i % 2] += x;
                                }
                            }
                            feed(lr[0], if channels == 1 { lr[0] } else { lr[1] });
                        }
                    }
                };
            }
            match data.sample_format() {
                SampleFormat::F32 => {
                    consume!(f32, 1.)
                }
                SampleFormat::I16 => {
                    consume!(i16, 32768.)
                }
                SampleFormat::I32 => {
                    consume!(i32, 2147483648.)
                }
                _ => {}
            }
        },
        move |_| flag.store(true, Ordering::Relaxed),
        None,
    )?;
    stream.play()?;
    meter.lock().unwrap().connected = true;
    while !failed.load(Ordering::Relaxed) {
        thread::sleep(Duration::from_millis(900));
        if host.default_output_device().as_ref() != Some(&output) {
            break;
        }
    }
    Ok(())
}
