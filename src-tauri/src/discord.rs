use ring::aead::{Aad, LessSafeKey, Nonce, UnboundKey, AES_128_GCM};
use serde_json::{json, Value};
use std::{
    net::UdpSocket,
    time::{Duration, SystemTime, UNIX_EPOCH},
};
use tokio::{
    io::{AsyncReadExt, AsyncWriteExt},
    net::windows::named_pipe::{ClientOptions, NamedPipeClient},
    sync::Mutex,
    time::timeout,
};

fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis() as u64
}
struct Pipe {
    id: String,
    stream: NamedPipeClient,
}
static LINK: Mutex<Option<Pipe>> = Mutex::const_new(None);
async fn exchange(s: &mut NamedPipeClient, op: u32, v: Value) -> Result<(), String> {
    let bytes = v.to_string();
    let mut frame = op.to_le_bytes().to_vec();
    frame.extend((bytes.len() as u32).to_le_bytes());
    frame.extend(bytes.as_bytes());
    s.write_all(&frame).await.map_err(|e| e.to_string())?;
    loop {
        let code = s.read_u32_le().await.map_err(|e| e.to_string())?;
        let n = s.read_u32_le().await.map_err(|e| e.to_string())?;
        if n > 1048576 || code == 2 {
            return Err("Discord disconnected".into());
        }
        let mut buf = vec![0; n as usize];
        s.read_exact(&mut buf).await.map_err(|e| e.to_string())?;
        if code == 3 {
            let mut pong = 4u32.to_le_bytes().to_vec();
            pong.extend(n.to_le_bytes());
            pong.extend(buf);
            s.write_all(&pong).await.map_err(|e| e.to_string())?;
            continue;
        }
        let msg: Value = serde_json::from_slice(&buf).map_err(|e| e.to_string())?;
        if msg["evt"] == "ERROR" {
            return Err("Discord rejected activity".into());
        }
        if (op == 0 && msg["evt"] == "READY") || (op == 1 && msg["nonce"] == v["nonce"]) {
            return Ok(());
        }
    }
}
#[tauri::command]
pub async fn discord_update(id: String, activity: Option<Value>) -> Result<(), String> {
    let mut guard = LINK.lock().await;
    let mut link = guard.take().filter(|p| p.id == id);
    if activity.is_none() {
        return Ok(());
    }
    if !(17..=20).contains(&id.len()) || !id.bytes().all(|b| b.is_ascii_digit()) {
        return Err("Application ID".into());
    }
    timeout(Duration::from_secs(3),async{
 if link.is_none(){
 let mut stream=(0..10).find_map(|i|ClientOptions::new().open(format!(r"\\.\pipe\discord-ipc-{}",i)).ok()).ok_or("Open Discord")?;
 exchange(&mut stream,0,json!({"v":1,"client_id":id})).await?;
 link=Some(Pipe{id,stream});
 }
 let p=link.as_mut().unwrap();
 exchange(&mut p.stream,1,json!({"cmd":"SET_ACTIVITY","args":{"pid":std::process::id(),"activity":activity},"nonce":now().to_string()})).await
 }).await.map_err(|_|"Discord timeout")??;
    *guard = link;
    Ok(())
}
#[tauri::command]
pub async fn discord_cover(title: String, artist: String) -> Option<String> {
    if title.is_empty() || artist.is_empty() || title.len() + artist.len() > 512 {
        return None;
    }
    let res = reqwest::Client::builder()
        .timeout(Duration::from_secs(6))
        .build()
        .ok()?
        .get("https://itunes.apple.com/search?entity=song&limit=12")
        .query(&[("term", format!("{artist} {title}"))])
        .send()
        .await
        .ok()?
        .bytes()
        .await
        .ok()?;
    let data: Value = serde_json::from_slice(&res).ok()?;
    let item = data["results"].as_array()?.iter().find(|v| {
        v["artistName"]
            .as_str()
            .is_some_and(|a| a.eq_ignore_ascii_case(&artist))
            && v["trackName"]
                .as_str()
                .is_some_and(|a| a.eq_ignore_ascii_case(&title))
    })?;
    let url = item["artworkUrl100"].as_str()?;
    let host = url.strip_prefix("https://")?.split('/').next()?;
    host.ends_with(".mzstatic.com")
        .then(|| url.replace("100x100bb", "600x600bb"))
}

struct Receiver {
    code: String,
    socket: UdpSocket,
    last: u64,
}
static PHONE: std::sync::Mutex<Option<Receiver>> = std::sync::Mutex::new(None);
#[tauri::command]
pub fn discord_phone(code: String) -> Result<Option<Value>, String> {
    let mut guard = PHONE.lock().map_err(|_| "busy")?;
    if code.len() != 32 || !code.bytes().all(|b| b.is_ascii_hexdigit()) {
        *guard = None;
        return Ok(None);
    }
    if guard.as_ref().is_none_or(|r| r.code != code) {
        let socket = UdpSocket::bind("0.0.0.0:45871").map_err(|e| e.to_string())?;
        socket.set_nonblocking(true).map_err(|e| e.to_string())?;
        *guard = Some(Receiver {
            code: code.clone(),
            socket,
            last: 0,
        });
    }
    let r = guard.as_mut().unwrap();
    let mut result = None;
    let mut buf = [0u8; 4096];
    for _ in 0..32 {
        let Ok((len, addr)) = r.socket.recv_from(&mut buf) else {
            break;
        };
        if len < 29
            || !matches!(addr.ip(),std::net::IpAddr::V4(a) if a.is_private()||a.is_loopback())
        {
            continue;
        }
        let key = u128::from_str_radix(&code, 16).unwrap().to_be_bytes();
        let cipher = LessSafeKey::new(UnboundKey::new(&AES_128_GCM, &key).unwrap());
        let nonce = Nonce::assume_unique_for_key(buf[..12].try_into().unwrap());
        let Ok(body) = cipher.open_in_place(nonce, Aad::empty(), &mut buf[12..len]) else {
            continue;
        };
        let Ok(msg) = serde_json::from_slice::<Value>(body) else {
            continue;
        };
        let stamp = msg["sent"].as_u64().unwrap_or(0);
        if stamp > r.last
            && stamp.abs_diff(now()) < 10000
            && msg["title"].is_string()
            && msg["artist"].is_string()
            && msg["position"].is_number()
            && msg["duration"].is_number()
            && msg["line"].is_string()
        {
            r.last = stamp;
            result = Some(msg);
        }
    }
    Ok(result)
}
