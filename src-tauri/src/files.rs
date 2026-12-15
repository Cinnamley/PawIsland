use crate::shelf::Shelf;
use std::{
    path::{Path, PathBuf},
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc, Mutex,
    },
};
use tauri::{Emitter, State, WebviewWindow};
use windows::{
    core::HSTRING,
    Win32::{
        Foundation::HWND,
        System::{
            Com::IDataObject,
            Ole::{OleInitialize, OleUninitialize, DROPEFFECT_COPY},
        },
        UI::Shell::{
            BHID_DataObject, IShellItem, IShellItemArray, SHCreateItemFromParsingName,
            SHCreateShellItemArrayFromShellItem, SHDoDragDrop,
        },
    },
};

#[derive(Default)]
pub struct Files {
    shelf: Mutex<Shelf>,
    recent: Mutex<crate::recent::Recent>,
    exporting: AtomicBool,
}
pub type SharedFiles = Arc<Files>;

#[derive(Clone, serde::Serialize)]
pub struct Snapshot {
    revision: u64,
    paths: Vec<PathBuf>,
}
fn snapshot(files: &Files) -> Snapshot {
    let shelf = files.shelf.lock().unwrap();
    Snapshot {
        revision: shelf.revision,
        paths: shelf.paths.clone(),
    }
}
#[tauri::command]
pub async fn shelf_list(files: State<'_, SharedFiles>) -> Result<Snapshot, String> {
    Ok(snapshot(&files))
}
#[tauri::command]
pub async fn shelf_forget(
    files: State<'_, SharedFiles>,
    path: PathBuf,
) -> Result<Snapshot, String> {
    files.shelf.lock().unwrap().forget(&path);
    Ok(snapshot(&files))
}
use std::{cell::Cell, ffi::OsString, os::windows::ffi::OsStringExt};
use windows::Win32::{
    Foundation::{HWND as WinHandle, LPARAM, POINTL},
    System::{
        Com::{DVASPECT_CONTENT, FORMATETC, TYMED_HGLOBAL},
        Ole::*,
        SystemServices::MODIFIERKEYS_FLAGS,
    },
    UI::{
        Shell::{DragQueryFileW, HDROP},
        WindowsAndMessaging::EnumChildWindows,
    },
};
use windows_core::{implement, Ref, BOOL};

#[implement(IDropTarget)]
struct Receiver {
    window: WebviewWindow,
    files: SharedFiles,
    valid: Cell<bool>,
}

fn local_paths(data: Ref<'_, IDataObject>) -> Vec<PathBuf> {
    let mut paths = vec![];
    let Some(data) = data.as_ref() else {
        return paths;
    };
    unsafe {
        let fmt = FORMATETC {
            cfFormat: CF_HDROP.0,
            dwAspect: DVASPECT_CONTENT.0,
            lindex: -1,
            tymed: TYMED_HGLOBAL.0 as u32,
            ..Default::default()
        };
        if let Ok(mut medium) = data.GetData(&fmt) {
            let h = HDROP(medium.u.hGlobal.0);
            for i in 0..DragQueryFileW(h, u32::MAX, None) {
                let mut buf = vec![0; DragQueryFileW(h, i, None) as usize + 1];
                let n = DragQueryFileW(h, i, Some(&mut buf)) as usize;
                if n > 0 {
                    paths.push(PathBuf::from(OsString::from_wide(&buf[..n])));
                }
            }
            ReleaseStgMedium(&mut medium);
        }
    }
    paths
}
impl IDropTarget_Impl for Receiver_Impl {
    fn DragEnter(
        &self,
        data: Ref<'_, IDataObject>,
        _: MODIFIERKEYS_FLAGS,
        _: &POINTL,
        e: *mut DROPEFFECT,
    ) -> windows_core::Result<()> {
        let n = if self.files.exporting.load(Ordering::Acquire) {
            0
        } else {
            local_paths(data).len()
        };
        self.valid.set(n > 0);
        let _ = self.window.emit("shelf-hover", n);
        unsafe { (*e).0 &= if n > 0 { DROPEFFECT_COPY.0 } else { 0 } };
        Ok(())
    }
    fn DragOver(
        &self,
        _: MODIFIERKEYS_FLAGS,
        _: &POINTL,
        e: *mut DROPEFFECT,
    ) -> windows_core::Result<()> {
        unsafe {
            (*e).0 &= if self.valid.get() {
                DROPEFFECT_COPY.0
            } else {
                0
            }
        };
        Ok(())
    }
    fn DragLeave(&self) -> windows_core::Result<()> {
        self.valid.set(false);
        let _ = self.window.emit("shelf-hover", 0usize);
        Ok(())
    }
    fn Drop(
        &self,
        data: Ref<'_, IDataObject>,
        _: MODIFIERKEYS_FLAGS,
        _: &POINTL,
        e: *mut DROPEFFECT,
    ) -> windows_core::Result<()> {
        let paths = if self.valid.get() && unsafe { (*e).0 & 1 != 0 } {
            local_paths(data)
        } else {
            vec![]
        };
        self.DragLeave()?;
        unsafe {
            *e = if paths.is_empty() {
                DROPEFFECT_NONE
            } else {
                DROPEFFECT_COPY
            }
        };
        if !paths.is_empty() {
            let (files, w) = (self.files.clone(), self.window.clone());
            std::thread::spawn(move || {
                let n = files.shelf.lock().unwrap().add(paths);
                let _ = w.emit("shelf-drop", (snapshot(&files), n));
            });
        }
        Ok(())
    }
}
// Wry disables WebView navigation on drop. Replace its child targets and cover the host HWND too.
pub fn install(w: &WebviewWindow, files: SharedFiles) -> windows_core::Result<()> {
    unsafe extern "system" fn register(child: WinHandle, param: LPARAM) -> BOOL {
        let target = &*(param.0 as *const IDropTarget);
        let _ = RevokeDragDrop(child);
        let _ = RegisterDragDrop(child, target);
        BOOL(1)
    }
    unsafe {
        OleInitialize(None)?;
        let root = WinHandle(w.hwnd().unwrap().0);
        let target: IDropTarget = Receiver {
            window: w.clone(),
            files,
            valid: Cell::new(false),
        }
        .into();
        let _ = RevokeDragDrop(root);
        RegisterDragDrop(root, &target)?;
        let _ = EnumChildWindows(
            Some(root),
            Some(register),
            LPARAM((&target as *const IDropTarget) as isize),
        );
        Ok(())
    }
}
fn checked(files: &Files, path: &Path) -> Result<PathBuf, String> {
    let p = files.shelf.lock().unwrap().lookup(path);
    p.ok_or_else(|| "Tệp không còn trong khay".into())
}

#[tauri::command]
pub async fn shelf_thumb(
    files: State<'_, SharedFiles>,
    path: PathBuf,
) -> Result<Option<String>, String> {
    let p = checked(&files, &path)?;
    tauri::async_runtime::spawn_blocking(move || {
        static DECODER: Mutex<()> = Mutex::new(());
        let _guard = DECODER.lock().ok()?;
        let png = crate::thumb::render(&p)?;
        Some(format!(
            "data:image/png;base64,{}",
            crate::desktop::encode_base64(&png)
        ))
    })
    .await
    .map_err(|e| e.to_string())
}

// SHDoDragDrop runs on the WebView's STA, after its IPC callback has returned.
async fn on_ui<T: Send + 'static>(
    w: WebviewWindow,
    action: impl FnOnce(HWND) -> Result<T, String> + Send + 'static,
) -> Result<T, String> {
    let (tx, rx) = std::sync::mpsc::sync_channel(1);
    let owner = w.clone();
    w.run_on_main_thread(move || {
        let result = owner.hwnd().map_err(|e| e.to_string()).and_then(|hwnd| {
            unsafe { OleInitialize(None) }.map_err(|e| e.to_string())?;
            let result = action(HWND(hwnd.0));
            unsafe { OleUninitialize() };
            result
        });
        let _ = tx.send(result);
    })
    .map_err(|e| e.to_string())?;
    tauri::async_runtime::spawn_blocking(move || rx.recv())
        .await
        .map_err(|e| e.to_string())?
        .map_err(|e| e.to_string())?
}
fn export_item(hwnd: HWND, path: &Path) -> windows::core::Result<bool> {
    unsafe {
        let item: IShellItem = SHCreateItemFromParsingName(&HSTRING::from(path.as_os_str()), None)?;
        let items: IShellItemArray = SHCreateShellItemArrayFromShellItem(&item)?;
        let data: IDataObject = items.BindToHandler(None, &BHID_DataObject)?;
        // Never offer MOVE or delete a reference after the destination accepts a drop.
        // A slow filesystem may outlive the pointer gesture. Never start a late drop.
        use windows::Win32::UI::Input::KeyboardAndMouse::{
            GetAsyncKeyState, VK_LBUTTON, VK_RBUTTON,
        };
        if GetAsyncKeyState(VK_LBUTTON.0 as i32) >= 0 && GetAsyncKeyState(VK_RBUTTON.0 as i32) >= 0
        {
            return Ok(false);
        }
        let effect = SHDoDragDrop(Some(hwnd), &data, None, DROPEFFECT_COPY)?;
        Ok(effect == DROPEFFECT_COPY)
    }
}
#[tauri::command]
pub async fn shelf_drag(
    window: WebviewWindow,
    files: State<'_, SharedFiles>,
    path: PathBuf,
) -> Result<bool, String> {
    let p = checked(&files, &path).or_else(|_| recent_path(&files, &path))?;
    if !p.is_file() {
        return Err("Không tìm thấy tệp gốc".into());
    }
    if files.exporting.swap(true, Ordering::AcqRel) {
        return Ok(false);
    }
    let result = on_ui(window, move |hwnd| {
        export_item(hwnd, &p).map_err(|_| "Windows không khởi tạo được thao tác kéo".into())
    })
    .await;
    files.exporting.store(false, Ordering::Release);
    result
}

fn pick_folder(hwnd: HWND) -> windows::core::Result<Option<PathBuf>> {
    use std::{ffi::OsString, os::windows::ffi::OsStringExt};
    use windows::Win32::{
        System::Com::{CoCreateInstance, CoTaskMemFree, CLSCTX_INPROC_SERVER},
        UI::Shell::{
            FileOpenDialog, IFileOpenDialog, FOS_DONTADDTORECENT, FOS_FORCEFILESYSTEM,
            FOS_PATHMUSTEXIST, FOS_PICKFOLDERS, SIGDN_FILESYSPATH,
        },
    };
    unsafe {
        let dialog: IFileOpenDialog =
            CoCreateInstance(&FileOpenDialog, None, CLSCTX_INPROC_SERVER)?;
        dialog.SetOptions(
            dialog.GetOptions()?
                | FOS_PICKFOLDERS
                | FOS_FORCEFILESYSTEM
                | FOS_PATHMUSTEXIST
                | FOS_DONTADDTORECENT,
        )?;
        dialog.SetTitle(windows::core::w!("Chọn thư mục cho Media gần đây"))?;
        if let Err(e) = dialog.Show(Some(hwnd)) {
            if e.code().0 as u32 == 0x800704c7 {
                return Ok(None);
            }
            return Err(e);
        }
        let ptr = dialog.GetResult()?.GetDisplayName(SIGDN_FILESYSPATH)?;
        let path = PathBuf::from(OsString::from_wide(ptr.as_wide()));
        CoTaskMemFree(Some(ptr.0.cast()));
        Ok(Some(path))
    }
}

#[tauri::command]
pub async fn recent_choose(
    window: WebviewWindow,
    files: State<'_, SharedFiles>,
) -> Result<Option<PathBuf>, String> {
    let path = on_ui(window, |hwnd| {
        pick_folder(hwnd).map_err(|_| "Không mở được hộp chọn thư mục".into())
    })
    .await?;
    if let Some(dir) = &path {
        crate::recent::validate(dir)
            .map_err(|_| "Chọn thư mục con có thể đọc, không dùng liên kết")?;
        let mut r = files.recent.lock().unwrap();
        if r.root != path {
            r.select(path.clone());
        }
    }
    Ok(path)
}

#[tauri::command]
pub fn recent_stop(files: State<'_, SharedFiles>) {
    files.recent.lock().unwrap().select(None);
}

#[tauri::command]
pub async fn recent_list(files: State<'_, SharedFiles>) -> Result<Vec<PathBuf>, String> {
    let (root, generation) = {
        let r = files.recent.lock().unwrap();
        (r.root.clone(), r.generation)
    };
    let Some(root) = root else { return Ok(vec![]) };
    let scan = tauri::async_runtime::spawn_blocking(move || crate::recent::scan(&root))
        .await
        .map_err(|e| e.to_string())?;
    let mut r = files.recent.lock().unwrap();
    if generation != r.generation {
        return Ok(vec![]);
    }
    match scan {
        Ok(paths) => {
            r.apply(generation, paths.clone());
            Ok(paths)
        }
        Err(_) => {
            r.paths.clear();
            Err("Không đọc được thư mục".into())
        }
    }
}
fn recent_path(files: &Files, path: &Path) -> Result<PathBuf, String> {
    files
        .recent
        .lock()
        .unwrap()
        .lookup(path)
        .ok_or_else(|| "Tệp không còn trong danh sách".into())
}
#[tauri::command]
pub async fn shelf_pin(files: State<'_, SharedFiles>, path: PathBuf) -> Result<Snapshot, String> {
    let p = recent_path(&files, &path)?;
    if !p.is_file() {
        return Err("Không tìm thấy tệp gốc".into());
    }
    files.shelf.lock().unwrap().add(vec![p]);
    Ok(snapshot(&files))
}
