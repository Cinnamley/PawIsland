use rustfft::{num_complex::Complex32, Fft, FftPlanner};
use std::sync::Arc;
pub const BANDS: usize = 24;
pub const N: usize = 2048;

// Real and imaginary components hold the left and right channels. Summing
// mirrored bin powers keeps out-of-phase stereo signals visible.
pub struct Analyzer {
    fft: Arc<dyn Fft<f32>>,
    buffer: Vec<Complex32>,
    scratch: Vec<Complex32>,
    window: Vec<f32>,
    bins: Vec<usize>,
    pos: usize,
}
impl Analyzer {
    pub fn new(rate: u32) -> Self {
        let fft = FftPlanner::new().plan_fft_forward(N);
        let scratch = vec![Complex32::default(); fft.get_inplace_scratch_len()];
        let window = (0..N)
            .map(|i| 0.5 - 0.5 * (std::f32::consts::TAU * i as f32 / N as f32).cos())
            .collect();
        let bins = (1..N / 2)
            .map(|i| {
                let hz = i as f32 * rate as f32 / N as f32;
                ((hz / 180.).ln_1p() / (1.0_f32 + 16000. / 180.).ln() * BANDS as f32) as usize
            })
            .collect();
        Self {
            fft,
            buffer: vec![Complex32::default(); N],
            scratch,
            window,
            bins,
            pos: 0,
        }
    }
    pub fn push(&mut self, left: f32, right: f32) -> Option<[f32; BANDS]> {
        self.buffer[self.pos] = Complex32::new(left, right) * self.window[self.pos];
        self.pos += 1;
        if self.pos < N {
            return None;
        }
        self.pos = 0;
        self.fft
            .process_with_scratch(&mut self.buffer, &mut self.scratch);
        let mut power = [0f32; BANDS];
        for (i, &band) in (1..N / 2).zip(&self.bins) {
            if band < BANDS {
                power[band] += self.buffer[i].norm_sqr() + self.buffer[N - i].norm_sqr();
            }
        }
        Some(
            power.map(|p| {
                ((10. * (p / (N * N) as f32).max(1e-12).log10() + 72.) / 68.).clamp(0., 1.)
            }),
        )
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn tones_and_silence() {
        for rate in [44100, 48000, 96000] {
            let mut a = Analyzer::new(rate);
            let mut previous = None;
            for hz in [100., 1000., 8000., 0.] {
                let mut bands = [0.; BANDS];
                for i in 0..N {
                    let s = (std::f32::consts::TAU * hz * i as f32 / rate as f32).sin() * 0.2;
                    if let Some(result) = a.push(s, -s) {
                        bands = result;
                    }
                }
                if hz == 0. {
                    assert_eq!(bands, [0.; BANDS]);
                    continue;
                }
                let peak = (0..BANDS)
                    .max_by(|&i, &j| bands[i].total_cmp(&bands[j]))
                    .unwrap();
                assert!(bands[peak] > 0.5);
                if let Some(p) = previous {
                    assert!(peak > p)
                }
                previous = Some(peak);
            }
        }
    }
}
