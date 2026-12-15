use std::{io::Cursor, path::Path};
pub fn render(p: &Path) -> Option<Vec<u8>> {
    let info = std::fs::symlink_metadata(p).ok()?;
    if !info.is_file() || info.len() > 64 * 1024 * 1024 {
        return None;
    }
    #[cfg(windows)]
    {
        use std::os::windows::fs::MetadataExt;
        if info.file_attributes() & (0x1000 | 0x40000 | 0x400000) != 0 {
            return None;
        }
    }
    let mut decoder = image::ImageReader::open(p)
        .ok()?
        .with_guessed_format()
        .ok()?;
    let mut limits = image::Limits::default();
    limits.max_image_width = Some(16384);
    limits.max_image_height = Some(16384);
    limits.max_alloc = Some(160 * 1024 * 1024);
    decoder.limits(limits);
    let img = decoder.decode().ok()?.thumbnail(112, 112);
    let mut buf = Cursor::new(Vec::new());
    img.write_to(&mut buf, image::ImageFormat::Png).ok()?;
    Some(buf.into_inner())
}
