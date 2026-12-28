// Native adaptation of wallpaper-cin's ribbon timing, follow camera and word entrances.
// Each record is eight floats: cue start/end (ms), center x/y, width, height, reserved x2.
// Output: dx, dy, ribbon head and tail, emphasis, bounce, zoom, opacity.
const STEP: usize = 8;
fn unit(v:f32)->f32 {v.clamp(0.,1.)}
fn ease(v:f32)->f32 {let t=unit(v); t*t*(3.-2.*t)}
fn render(input:&[f32],out:&mut [f32],t:f32,duration:f32,bass:f32) {
    let n=input.len()/STEP;
    let word=|i:usize| &input[i*STEP..i*STEP+STEP];
    let idx=(0..n).rev().find(|&i| t>=word(i)[0]).unwrap_or(0);
    let cur=word(idx);
    let next=word((idx+1).min(n-1));
    let phase=ease((t-cur[0])/(cur[1]-cur[0]).max(140.));
    let fast=(duration/2400.).clamp(0.28,1.);
    let enter=ease(t/(230.*fast));
    let leave=ease(1.-(duration-t)/(360.*fast));
    let global=unit((t-word(0)[0])/(word(n-1)[1]-word(0)[0]).max(250.));
    let local=(idx as f32+phase)/n as f32;
    let head=0.78*local+0.22*global;
    let reveal=ease((global-0.75)*4.);
    let zoom=1.+(0.056+0.022*unit(bass))*(1.-reveal)-0.12*(1.-enter);
    let focus_x=cur[2]+(next[2]-cur[2])*phase;
    let focus_y=cur[3]+(next[3]-cur[3])*phase;
    for (i,dst) in out.chunks_exact_mut(STEP).enumerate(){
        let s=word(i);
        let distance=i as f32-idx as f32;
        let active=unit(1.-(distance-phase).abs());
        let pop=ease((t-s[0]+110.*fast)/(180.*fast));
        let age=unit((t-s[0])/(380.*fast));
        let bounce=(age*std::f32::consts::PI).sin()*(1.-age);
        let scale=zoom*(0.96+0.04*pop+0.14*bounce+0.035*active);
        let x=(s[2]-focus_x)*(zoom-1.);
        let y=(s[3]-focus_y)*(zoom-1.)+s[5]*(0.18*(1.-pop)-0.08*bounce-0.24*leave);
        let opacity=enter*(1.-leave)*(0.39+0.46*pop+0.15*active);
        let start=i as f32/n as f32;
        let sweep=unit((head-start)*n as f32);
        let tail=unit((head-start-0.26)*n as f32);
        dst.copy_from_slice(&[x,y,sweep,tail,active,bounce,scale,opacity]);
    }
}
/// Called by bridge.c with two distinct, aligned direct buffers of n records.
#[no_mangle]
pub unsafe extern "C" fn paw_scene(src:*const f32,dst:*mut f32,n:usize,t:f32,d:f32,b:f32){
    if n==0 || n>4096 || src.is_null() || dst.is_null(){return;}
    render(std::slice::from_raw_parts(src,n*STEP),std::slice::from_raw_parts_mut(dst,n*STEP),t,d,b);
}
#[test]
fn timing_and_seek(){
    let src=[0.,500.,-60.,0.,100.,36.,0.,0.,500.,900.,60.,0.,100.,36.,0.,0.];
    let mut out=[0.;16];
    render(&src,&mut out,0.,1400.,0.);assert_eq!(out[7],0.);
    render(&src,&mut out,520.,1400.,1.);assert!(out[12]>out[4]);let saved=out;
    render(&src,&mut out,1400.,1400.,0.);assert_eq!(out[15],0.);
    render(&src,&mut out,520.,1400.,1.);assert_eq!(saved,out);
    render(&src,&mut out,250.,1400.,0.);assert!(out[2]>0. && out[2]<1.);
}
