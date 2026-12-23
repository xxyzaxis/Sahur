#[cfg(windows)]
pub fn frame(hwnd: isize, caption: u32, text: u32, is_dark: bool) -> bool {
    use windows_sys::Win32::Graphics::Dwm::{
        DwmSetWindowAttribute, DWMWA_CAPTION_COLOR, DWMWA_TEXT_COLOR, DWMWA_USE_IMMERSIVE_DARK_MODE,
    };

    if hwnd == 0 {
        return false;
    }

    let set = |attribute: u32, value: u32| -> bool {
        unsafe {
            DwmSetWindowAttribute(
                hwnd as _,
                attribute,
                &value as *const u32 as *const core::ffi::c_void,
                core::mem::size_of::<u32>() as u32,
            ) >= 0
        }
    };

    let mode = set(DWMWA_USE_IMMERSIVE_DARK_MODE as u32, is_dark as u32);
    let painted = set(DWMWA_CAPTION_COLOR as u32, colorref(caption));
    set(DWMWA_TEXT_COLOR as u32, colorref(text));

    mode || painted
}

#[cfg(not(windows))]
pub fn frame(_hwnd: isize, _caption: u32, _text: u32, _is_dark: bool) -> bool {
    false
}

#[cfg(any(windows, test))]
fn colorref(rgb: u32) -> u32 {
    (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF
}

#[cfg(test)]
mod tests {
    #[test]
    fn rgb_becomes_bgr() {
        assert_eq!(super::colorref(0xFF12_3456), 0x0056_3412);
    }
}
