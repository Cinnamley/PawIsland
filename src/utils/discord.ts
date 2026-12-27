import {useEffect,useRef} from "react";
import {invoke} from "@tauri-apps/api/core";
import type {LyricLine} from "./lyrics";

export type Options={on:boolean,id:string,cover:boolean,cin:boolean,lyrics:boolean,smart:boolean,offset:number,idle:string,source:string,code:string};
export const defaults:Options={on:false,id:"1586792938791243998",cover:false,cin:true,lyrics:true,smart:true,offset:3150,idle:"",source:"",code:""};
type Track={title:string,artist:string,playing:boolean,position:number,duration:number,source?:string};
type Phone=Track & {line:string};
const icons="1586795503666860043 1586795506477174945 1586795509308334080 1586795512194007051 1586795515218231437 1586795517856186661 1586795520570171504 1586795523468304535 1586795526383476848 1586795528656781464 1586795531005329449 1586795533391888628".split(" ");
const clip=(s:string)=>Array.from(s).slice(0,120).join("");
export function captionAt(lines:LyricLine[],time:number,smart:boolean){
 let i=lines.length-1;
 while(i>=0 && lines[i].start>time)i--;
 if(i<0 || time-lines[i].start>16)return "";
 const text=lines[i].text.trim();
 if(!text)return "";
 let count=1;
 while(i>=count && lines[i-count].text.trim()===text)count++;
 if(count>1)return text+" ×"+count;
 const next=lines[i+1];
 if(smart && next && next.start-lines[i].start<4.2 && next.text && next.text!==text && next.text.length+text.length<=117)return text+" / "+next.text;
 return text;
}
export function useDiscord(native:boolean,options:Options|undefined,song:Track,time:number,lines?:LyricLine[]){
 const live=useRef({options,song,time,lines});
 live.current={options,song,time,lines};
 useEffect(()=>{
 if(!native||options?.on!==true)return;
 let stopped=false,busy=false,signature="",last=0,seen=0,phone:Phone|null=null,art="",key="",nextPoll=0;
  let lastReport="";
 const report=(text:string)=>{
   if(text===lastReport)return;
   lastReport=text;
   window.dispatchEvent(new CustomEvent("paw-discord",{detail:text}));
 };
 async function tick(){
 if(busy||stopped)return;
 busy=true;
 try{
 const {song,time,lines,options:o}=live.current;
 if(o?.on!==true)return;
 const now=Date.now();
 if(o.code && now>=nextPoll){
 nextPoll=now+500;
 const packet=await invoke<Phone|null>("discord_phone",{code:o.code});
 if(packet){phone=packet;seen=now}
 }
 if(stopped)return;
 const mobile=phone && now-seen<3500?phone:null;
 const track=mobile||song;
 const active=!!track.title && (mobile||song.playing) && (mobile||!o.source||song.source===o.source);
 const title=active?track.title.trim():"",artist=active?track.artist.trim():"";
 const lookup=o.cover && artist && title?JSON.stringify([title,artist]):"";
 if(lookup!==key){
 key=lookup;art="";
 if(key)void invoke<string|null>("discord_cover",{title,artist}).then(url=>{if(key===lookup)art=url||""}).catch(()=>{});
 }
 const details=clip(active?[title,artist].filter(Boolean).join(" — "):o.idle.trim());
 if(!details){
 if(signature){await invoke("discord_update",{id:o.id,activity:null});signature=""}
 report("Chờ nhạc");return;
 }
 const lyric=active&&o.lyrics?(mobile?mobile.line:captionAt(lines||[],time+o.offset/1000,o.smart)):"";
 const state=clip(lyric||artist);
 const n=Math.floor(now/30000)%icons.length;
 const icon="https://cdn.discordapp.com/emojis/"+icons[n]+".png?size=128";
 const assets=art?{large_image:art,large_text:details,...(o.cin?{small_image:icon,small_text:"Cin"}:{})}:o.cin?{large_image:icon,large_text:"Cin"}:undefined;
 const start=Math.floor(now/1000-track.position);
 const timestamps=active&&track.duration>0&&track.position>=0?{start,end:start+Math.round(track.duration)}:undefined;
 const sig=JSON.stringify([details,state,assets,!!mobile]);
 if((sig===signature && now-last<30000)||now-last<4200)return;
 last=now;
 await invoke("discord_update",{id:o.id,activity:{details,...(state?{state}:{}),assets,timestamps}});
 signature=sig;report(mobile?"Đã kết nối Android":"Đã kết nối Discord");
 }catch(e){report(String(e));last=Date.now()}finally{busy=false}
 }
 const timer=setInterval(tick,100);
 return ()=>{stopped=true;clearInterval(timer);void invoke("discord_update",{id:options.id,activity:null});void invoke("discord_phone",{code:""})}
 },[native,options?.on,options?.id,options?.code]);
}
