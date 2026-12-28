// Native adaptation of wallpaper-cin's ribbon timing, follow camera and word entrances.
// Each record is eight floats: cue start/end (ms), center x/y, width, height, layout, emphasis.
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
    let style=word(0)[6] as i32;
    let hero=word(0)[7];
    let fast=(duration/2400.).clamp(0.28,1.);
    let enter=ease(t/(230.*fast));
    let leave=ease(1.-(duration-t)/(360.*fast));
    let global=unit((t-word(0)[0])/(word(n-1)[1]-word(0)[0]).max(250.));
    let local=(idx as f32+phase)/n as f32;
    let head=0.78*local+0.22*global;
    let reveal=ease((global-0.75)*4.);
    let dolly=if style==0 {0.085} else {0.035};
    let zoom=1.+(dolly+0.025*hero+0.018*unit(bass))*(1.-reveal)-0.14*(1.-enter);
    let side=if style==2 {-1.} else {1.};
    let focus_x=cur[2]+(next[2]-cur[2])*phase;
    let focus_y=cur[3]+(next[3]-cur[3])*phase;
    for (i,dst) in out.chunks_exact_mut(STEP).enumerate(){
        let s=word(i);
        let distance=i as f32-idx as f32;
        let active=unit(1.-(distance-if idx+1<n {phase}else{0.}).abs());
        let pop=ease((t-s[0]+110.*fast)/(180.*fast));
        let age=unit((t-s[0])/(380.*fast));
        let bounce=(age*std::f32::consts::PI).sin()*(1.-age);
        let rank=i as f32/n as f32;
        let gate=ease((t/(fast*330.)-rank*0.52)*1.65);
        let exit=ease((leave-0.28*rank)/0.72);
        let offset=if style==1 {s[2]*0.115} else if style==2 {
            (rank*6.28+global*3.14).sin()*s[5]*0.095
        } else {0.};
        let fly=side*s[5]*((1.-gate)*0.75-exit*0.48);
        let scale=zoom*(0.96+0.04*pop+(0.14+hero*0.065)*bounce+0.035*active-0.18*exit);
        let x=(s[2]-focus_x)*(zoom-1.)+fly;
        let y=offset+(s[3]-focus_y)*(zoom-1.)+s[5]*(0.18*(1.-pop)-0.08*bounce-0.24*leave);
        let opacity=enter*gate*(1.-exit);
        let start=i as f32/n as f32;
        let sweep=unit((head-start)*n as f32);
        let tail=unit((head-start-0.26)*n as f32);
        dst.copy_from_slice(&[x,y,sweep,tail,active,bounce,scale,opacity]);
    }
}
// A second block of eight floats per word holds the camera pose and exit cue.
fn poses(src:&[f32],out:&mut [f32],t:f32,d:f32,energy:f32){
    let count=src.len()/STEP;
    let style=src[6] as i32;
    let hero=src[7];
    let u=unit(t/d.max(1.));
    let shot=if count<=2 {0} else if hero>0. {2} else {style};
    let tempo=(d/2100.).clamp(0.24,1.);
    for (i,p) in out.chunks_exact_mut(STEP).enumerate(){
        let w=&src[i*STEP..];
        let rank=(i as f32+0.5)/count as f32;
        let dir=if i%2==0 {1.}else{-1.};
        let open=1.-ease(t/(330.*tempo)-0.24*rank);
        let exit=ease(1.-(d-t)/((290.+rank*135.)*tempo));
        let attack=1.-ease((t-w[0]).abs()/(270.*tempo));
        let roll=(u*std::f32::consts::PI).sin();
        let yaw=match shot {0=>-24.*open+8.*roll,1=>dir*17.*open,2=>12.*(2.*u-1.),_=>6.*dir*roll};
        let pitch=dir*(15.*open+5.*attack-19.*exit);
        let z=1.-0.19*open+0.045*attack+0.035*hero*energy;
        let sweep=if shot==0 {0.14*exit} else {0.};
        p.copy_from_slice(&[yaw,pitch,dir*exit*9.,z+sweep,exit,dir,attack,shot as f32]);
    }
}
/// Called by bridge.c with two distinct, aligned direct buffers of n records.
#[no_mangle]
pub unsafe extern "C" fn paw_scene(src:*const f32,dst:*mut f32,n:usize,t:f32,d:f32,b:f32){
    if n==0 || n>4096 || src.is_null() || dst.is_null(){return;}
    let input=std::slice::from_raw_parts(src,n*STEP);
    let (motion,camera)=std::slice::from_raw_parts_mut(dst,n*STEP*2).split_at_mut(n*STEP);
    render(input,motion,t,d,b);
    poses(input,camera,t,d,b);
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

#[test]
fn layouts_have_distinct_motion_and_finite_rapid_cues(){
    let mut a=[0.,0.,40.,0.,60.,40.,0.,1.];
    let mut out=[0.;8];
    render(&a,&mut out,60.,180.,0.);
    let first=out;
    a[6]=1.;
    render(&a,&mut out,60.,180.,0.);
    assert_ne!(first[1],out[1]);
    assert!(out.iter().all(|x|x.is_finite()));
    render(&a,&mut out,180.,180.,1.);
    assert!(out[7]<0.001);
}

#[test]
fn director_seeks_and_exits(){
    let src=[0.,500.,0.,0.,30.,20.,1.,1.];
    let mut pose=[0.;8];
    poses(&src,&mut pose,0.,700.,0.);
    assert!(pose[0].abs()>10. && pose[4]==0.);
    poses(&src,&mut pose,700.,700.,1.);
    assert_eq!(pose[4],1.);
    poses(&src,&mut pose,100.,700.,0.);
    assert_eq!(pose[4],0.);
}
