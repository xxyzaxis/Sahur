use std::sync::atomic::{AtomicBool, Ordering};

static ENABLED: AtomicBool = AtomicBool::new(true);

pub fn enable(is_on: bool) {
    ENABLED.store(is_on, Ordering::Relaxed);
}

#[cfg(any(windows, test))]
fn is_ours(name: &str, id: &str) -> bool {
    let id = id.to_lowercase();

    name.starts_with("Сахур") || id.ends_with("sahur.exe") || id.ends_with("com.sahur.app")
}

#[cfg(windows)]
mod watch {
    use super::{is_ours, ENABLED};
    use std::sync::atomic::{AtomicBool, Ordering};
    use std::sync::mpsc::{channel, Receiver, Sender};
    use std::sync::{Mutex, OnceLock};
    use std::time::Duration;
    use windows::Win32::Foundation::{LPARAM, LRESULT, POINT, RECT, WPARAM};
    use windows::Win32::System::Com::{CoCreateInstance, CoInitializeEx, CLSCTX_INPROC_SERVER, COINIT_MULTITHREADED};
    use windows::Win32::System::Threading::GetCurrentThreadId;
    use windows::Win32::UI::Accessibility::{CUIAutomation, IUIAutomation, IUIAutomationElement};
    use windows::Win32::UI::WindowsAndMessaging::{
        CallNextHookEx, GetAncestor, GetClassNameW, GetCursorPos, GetMessageW, PostThreadMessageW, SetWindowsHookExW,
        UnhookWindowsHookEx, WindowFromPoint, GA_ROOT, MSG, MSLLHOOKSTRUCT, WH_MOUSE_LL, WM_MBUTTONDOWN, WM_MBUTTONUP, WM_MOUSEWHEEL, WM_QUIT,
    };

    static BUTTON: Mutex<Option<RECT>> = Mutex::new(None);
    static IS_PRESSED: AtomicBool = AtomicBool::new(false);
    static TURNS: OnceLock<Sender<i32>> = OnceLock::new();

    fn holds(area: &RECT, at: &POINT) -> bool {
        at.x >= area.left && at.x < area.right && at.y >= area.top && at.y < area.bottom
    }

    unsafe extern "system" fn hear(code: i32, w: WPARAM, l: LPARAM) -> LRESULT {
        let kind = w.0 as u32;

        if code >= 0 && matches!(kind, WM_MOUSEWHEEL | WM_MBUTTONDOWN | WM_MBUTTONUP) {
            let event = &*(l.0 as *const MSLLHOOKSTRUCT);
            let is_over = BUTTON.lock().is_ok_and(|area| area.is_some_and(|area| holds(&area, &event.pt)));
            let is_taken = kind == WM_MBUTTONUP && IS_PRESSED.swap(false, Ordering::Relaxed);

            if is_taken {
                return LRESULT(1);
            }

            if is_over && kind != WM_MBUTTONUP {
                let turn = if kind == WM_MOUSEWHEEL { (event.mouseData >> 16) as i16 as i32 } else { i32::MAX };

                if let Some(turns) = TURNS.get() {
                    let _ = turns.send(turn);
                }

                if kind == WM_MBUTTONDOWN {
                    IS_PRESSED.store(true, Ordering::Relaxed);
                    return LRESULT(1);
                }
            }
        }

        CallNextHookEx(None, code, w, l)
    }

    fn listen() -> Option<u32> {
        let (ready, started) = channel();

        std::thread::spawn(move || unsafe {
            let Ok(hook) = SetWindowsHookExW(WH_MOUSE_LL, Some(hear), None, 0) else {
                let _ = ready.send(None);
                return;
            };

            let mut message = MSG::default();
            let _ = ready.send(Some(GetCurrentThreadId()));

            while GetMessageW(&mut message, None, 0, 0).0 > 0 {}

            let _ = UnhookWindowsHookEx(hook);
        });

        started.recv().ok().flatten()
    }

    unsafe fn button_at(at: POINT, reader: &IUIAutomation) -> Option<RECT> {
        let root = GetAncestor(WindowFromPoint(at), GA_ROOT);
        let mut class = [0u16; 64];
        let length = GetClassNameW(root, &mut class) as usize;

        if !matches!(String::from_utf16_lossy(&class[..length]).as_str(), "Shell_TrayWnd" | "Shell_SecondaryTrayWnd") {
            return None;
        }

        let walker = reader.ControlViewWalker().ok()?;
        let mut element: IUIAutomationElement = reader.ElementFromPoint(at).ok()?;

        for _ in 0..4 {
            let name = element.CurrentName().map(|text| text.to_string()).unwrap_or_default();
            let id = element.CurrentAutomationId().map(|text| text.to_string()).unwrap_or_default();

            if is_ours(&name, &id) {
                return element.CurrentBoundingRectangle().ok();
            }

            element = walker.GetParentElement(&element).ok()?;
        }

        None
    }

    fn watch() {
        unsafe {
            let _ = CoInitializeEx(None, COINIT_MULTITHREADED);

            let reader: IUIAutomation = match CoCreateInstance(&CUIAutomation, None, CLSCTX_INPROC_SERVER) {
                Ok(reader) => reader,
                Err(e) => {
                    eprintln!("[TaskbarWheel] the taskbar cannot be read: {e}");
                    return;
                }
            };
            let mut listener: Option<u32> = None;

            loop {
                let is_enabled = ENABLED.load(Ordering::Relaxed);
                std::thread::sleep(Duration::from_millis(if is_enabled { 150 } else { 1000 }));

                let mut at = POINT::default();
                let found = if is_enabled && GetCursorPos(&mut at).is_ok() { button_at(at, &reader) } else { None };

                if let Ok(mut area) = BUTTON.lock() {
                    *area = found;
                }

                if found.is_some() && listener.is_none() {
                    listener = listen();
                } else if found.is_none() && !IS_PRESSED.load(Ordering::Relaxed) {
                    if let Some(thread) = listener.take() {
                        let _ = PostThreadMessageW(thread, WM_QUIT, WPARAM(0), LPARAM(0));
                    }
                }
            }
        }
    }

    pub fn next() -> i32 {
        static HEARD: OnceLock<Mutex<Receiver<i32>>> = OnceLock::new();

        let heard = HEARD.get_or_init(|| {
            let (sender, receiver) = channel();
            let _ = TURNS.set(sender);
            std::thread::spawn(watch);
            Mutex::new(receiver)
        });

        heard.lock().ok().and_then(|turns| turns.recv().ok()).unwrap_or(0)
    }
}

#[cfg(windows)]
pub use watch::next;

#[cfg(not(windows))]
pub fn next() -> i32 {
    0
}

#[cfg(test)]
mod tests {
    use super::is_ours;

    #[test]
    fn only_our_button_counts() {
        assert!(is_ours("Сахур", ""));
        assert!(is_ours("Сахур - 1 running window", "Appid: something"));
        assert!(is_ours("", "Appid: C:\\Users\\me\\AppData\\Local\\Programs\\Sahur\\Sahur.exe"));
        assert!(!is_ours("Spotify - 1 running window", "Appid: Spotify.exe"));
        assert!(!is_ours("", ""));
    }
}
