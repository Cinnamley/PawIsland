use crate::spectrum::{Analyzer, BANDS};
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
    bands: [f32; BANDS],
    connected: bool,
}
pub type Meter = Arc<Mutex<Reading>>;
#[tauri::command]
pub fn spectrum(state: tauri::State<Meter>) -> Option<[f32; BANDS]> {
    let data = state.lock().unwrap();
    if !data.connected {
        return None;
    }
    Some(
        if data
            .last
            .is_some_and(|t| t.elapsed() < Duration::from_millis(160))
        {
            data.bands
        } else {
            [0.; BANDS]
        },
    )
}
pub fn run(meter: Meter) {
    let mut retry = 2;
    loop {
        let started = Instant::now();
        let _ = listen(&meter);
        if started.elapsed() >= Duration::from_secs(30) {
            retry = 2;
        }
        *meter.lock().unwrap() = Reading::default();
        thread::sleep(Duration::from_secs(retry));
        retry = (retry * 2).min(60);
    }
}
fn listen(meter: &Meter) -> Result<(), Box<dyn std::error::Error>> {
    let host = WasapiHost::new()?;
    // A render endpoint as input selects WASAPI loopback. Never fall back to mic.
    let output = host.default_output_device().ok_or("no output")?;
    let config = output.default_output_config()?;
    let channels = config.channels() as usize;
    if channels == 0 { return Err("invalid output channels".into()); }
    let mut analyzer = Analyzer::new(config.sample_rate().0);
    let shared = meter.clone();
    let failed = Arc::new(AtomicBool::new(false));
    let flag = failed.clone();
    let stream = output.build_input_stream_raw(
        &config.config(),
        config.sample_format(),
        move |data, _| {
            let mut feed = |l: f32, r: f32| {
                if let Some(bands) = analyzer.push(l, r) {
                    if let Ok(mut m) = shared.try_lock() {
                        m.bands = bands;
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
                                lr[i % 2] += sample as f32 / $scale;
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
