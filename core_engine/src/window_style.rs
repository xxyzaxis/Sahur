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

#[cfg(windows)]
mod chrome {
    use std::sync::atomic::{AtomicIsize, Ordering};
    use windows_sys::Win32::Foundation::{HWND, LPARAM, LRESULT, WPARAM};
    use windows_sys::Win32::UI::Input::KeyboardAndMouse::{GetCapture, ReleaseCapture};
    use windows_sys::Win32::UI::WindowsAndMessaging::{
        CallWindowProcW, DefWindowProcW, GetSystemMetrics, IsZoomed, PostMessageW, SetWindowLongPtrW, SetWindowPos,
        GWLP_WNDPROC, NCCALCSIZE_PARAMS, SM_CXPADDEDBORDER, SM_CYSIZEFRAME, SWP_FRAMECHANGED, SWP_NOACTIVATE,
        SWP_NOMOVE, SWP_NOSIZE, SWP_NOZORDER, WM_APP, WM_LBUTTONUP, WM_NCCALCSIZE, WM_SYSCOMMAND,
    };

    static ORIGINAL: AtomicIsize = AtomicIsize::new(0);

    unsafe fn original(hwnd: HWND, message: u32, w: WPARAM, l: LPARAM) -> LRESULT {
        match ORIGINAL.load(Ordering::Acquire) {
            0 => DefWindowProcW(hwnd, message, w, l),
            address => CallWindowProcW(std::mem::transmute(address), hwnd, message, w, l),
        }
    }

    unsafe extern "system" fn procedure(hwnd: HWND, message: u32, w: WPARAM, l: LPARAM) -> LRESULT {
        if message == WM_NCCALCSIZE && w != 0 {
            let top = (*(l as *const NCCALCSIZE_PARAMS)).rgrc[0].top;
            let answer = original(hwnd, message, w, l);
            let inset = if IsZoomed(hwnd) != 0 {
                GetSystemMetrics(SM_CYSIZEFRAME) + GetSystemMetrics(SM_CXPADDEDBORDER)
            } else {
                0
            };
            (*(l as *mut NCCALCSIZE_PARAMS)).rgrc[0].top = top + inset;
            return answer;
        }

        if message == WM_APP + 0x51 {
            let captured = GetCapture();
            ReleaseCapture();
            original(hwnd, WM_SYSCOMMAND, w, l);
            if !captured.is_null() {
                PostMessageW(captured, WM_LBUTTONUP, 0, 0);
            }
            return 0;
        }

        original(hwnd, message, w, l)
    }

    pub fn install(hwnd: isize) -> bool {
        if hwnd == 0 || ORIGINAL.load(Ordering::Acquire) != 0 {
            return false;
        }

        unsafe {
            let previous = SetWindowLongPtrW(hwnd as HWND, GWLP_WNDPROC, procedure as *const () as isize);
            if previous == 0 {
                return false;
            }
            ORIGINAL.store(previous, Ordering::Release);
            SetWindowPos(
                hwnd as HWND, std::ptr::null_mut(), 0, 0, 0, 0,
                SWP_FRAMECHANGED | SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE,
            );
        }

        true
    }

    pub fn grab(hwnd: isize, action: u32) {
        unsafe {
            PostMessageW(hwnd as HWND, WM_APP + 0x51, action as WPARAM, 0);
        }
    }
}

#[cfg(windows)]
pub use chrome::{grab, install};

#[cfg(not(windows))]
pub fn install(_hwnd: isize) -> bool {
    false
}

#[cfg(not(windows))]
pub fn grab(_hwnd: isize, _action: u32) {}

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
