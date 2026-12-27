import {useEffect,useState} from "react";
import {defaults,type Options} from "../utils/discord";

export function DiscordSettings({value,save}:{value?:Options,save:(v:Options)=>void}){
 const o={...defaults,...value};
 const [status,set]=useState("");
 useEffect(()=>{
 const receive=(e:Event)=>set((e as CustomEvent).detail);
 window.addEventListener("paw-discord",receive);
 return ()=>window.removeEventListener("paw-discord",receive);
 },[]);
 const flag=(k:"on"|"cover"|"cin"|"lyrics"|"smart",label:string)=>
 <label className="check-row"><input type="checkbox" checked={o[k]} onChange={e=>save({...o,[k]:e.target.checked})}/>{label}</label>;
 return <div style={{display:"grid",gap:8,fontSize:12,overflowWrap:"anywhere"}}>
 {flag("on","Discord Rich Presence")}
 {o.on&&<>
 <small>{status||"Chờ cập nhật tiếp theo"} · Chia sẻ tên bài, nghệ sĩ và nội dung đã chọn lên Discord. Tắt Cin.ps1 trước khi dùng.</small>
 {(["id","source","idle"] as const).map((k,i)=><label key={k}>{["Application ID","Ứng dụng Windows (để trống cho tất cả)","Khi dừng nhạc (để trống để ẩn)"][i]}
 <input style={{width:"95%"}} value={o[k]} onChange={e=>save({...o,[k]:e.target.value})}/></label>)}
 {flag("cover","Tìm bìa qua iTunes (gửi tên bài và nghệ sĩ)")}
 {flag("cin","Ảnh Cin luân phiên")}
 {flag("lyrics","Hiện lời bài hát")}
 {flag("smart","Gộp câu nhanh trên PC")}
 <label>Bù lời PC · {o.offset} ms<input type="range" min="-10000" max="10000" step="50" value={o.offset} onChange={e=>save({...o,offset:+e.target.value})}/></label>
 <button type="button" onClick={()=>save({...o,code:o.code?"":Array.from(crypto.getRandomValues(new Uint8Array(16)),v=>v.toString(16).padStart(2,"0")).join("")})}>{o.code?"Ngắt Android":"Ghép Android qua Wi-Fi"}</button>
 {o.code&&<small>Nhập IPv4 của PC và mã riêng này trên Android. Không chia sẻ mã. <code>{o.code}</code></small>}
 </>}
 </div>
}
