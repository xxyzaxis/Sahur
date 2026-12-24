use std::borrow::Cow;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use sahur_installer::{folder, online, Failure};
use serde_json::{json, Value};
use tao::dpi::{LogicalSize, PhysicalPosition};
use tao::event::{Event, StartCause, WindowEvent};
use tao::event_loop::{ControlFlow, EventLoopBuilder};
use tao::window::WindowBuilder;
use wry::http::Response;
use wry::{WebContext, WebViewBuilder};

use crate::system::{self, Options, Setup};

enum Message {
	FromPage(String),
	ToPage(Value),
	Installed(PathBuf, bool),
	Ended(Value, i32),
}

fn greeting(setup: &Setup, chosen: &Path, is_uninstall: bool) -> Value {
	let is_known = setup.payload.is_some() || setup.release.is_some();

	json!({
		"type": "start",
		"system": std::env::consts::OS,
		"mode": if is_uninstall { "uninstall" } else if !is_known { "checking" } else if setup.args.update { "update" } else { "install" },
		"version": setup.payload.as_ref().map(|payload| payload.version.clone()).or_else(|| setup.release.as_ref().map(|release| release.version.clone())),
		"online": setup.payload.is_none(),
		"installed": setup.existing.as_deref().and_then(folder::manifest).map(|manifest| manifest.version),
		"folder": folder::choose(chosen).unwrap_or_else(|_| chosen.to_path_buf()),
		"size": setup.payload.as_ref().map(|payload| payload.unpacked).or_else(|| setup.release.as_ref().map(|release| release.size)),
		"desktop": setup.options.desktop,
		"startMenu": setup.options.start_menu,
		"startup": setup.options.startup,
	})
}

pub fn open(setup: Setup, chosen: PathBuf, is_uninstall: bool) -> Setup {
	let event_loop = EventLoopBuilder::<Message>::with_user_event().build();
	let proxy = event_loop.create_proxy();
	let size = LogicalSize::new(560.0, 432.0);

	let builder = WindowBuilder::new()
		.with_title(if is_uninstall { "Uninstall Сахур" } else { "Сахур Setup" })
		.with_inner_size(size)
		.with_resizable(false)
		.with_maximizable(false)
		.with_decorations(cfg!(target_os = "macos"))
		.with_visible(false)
		.with_background_color((26, 27, 29, 255));

	#[cfg(windows)]
	let builder = {
		use tao::platform::windows::{IconExtWindows, WindowBuilderExtWindows};

		builder.with_undecorated_shadow(true).with_window_icon(tao::window::Icon::from_resource(1, None).ok())
	};

	#[cfg(target_os = "macos")]
	let builder = {
		use tao::platform::macos::WindowBuilderExtMacOS;

		builder.with_titlebar_transparent(true).with_title_hidden(true).with_fullsize_content_view(true)
	};

	let Ok(window) = builder.build(&event_loop) else {
		return setup;
	};

	let actual = if cfg!(target_os = "linux") { size.to_physical(window.scale_factor()) } else { window.outer_size() };

	if let Some(monitor) = window.current_monitor().or_else(|| window.primary_monitor()) {
		let (origin, area) = (monitor.position(), monitor.size());
		let x = origin.x + (area.width as i32 - actual.width as i32) / 2;
		let y = origin.y + (area.height as i32 - actual.height as i32) / 2;
		window.set_outer_position(PhysicalPosition::new(x, y));
	}

	#[cfg(windows)]
	unsafe {
		use tao::platform::windows::WindowExtWindows;
		use windows::Win32::Foundation::HWND;
		use windows::Win32::Graphics::Dwm::{DwmSetWindowAttribute, DWMWA_WINDOW_CORNER_PREFERENCE, DWMWCP_ROUND};
		use windows::Win32::Graphics::Gdi::{CreateRoundRectRgn, SetWindowRgn};

		let handle = HWND(window.hwnd() as _);
		let corners = DWMWCP_ROUND;
		let is_rounded = DwmSetWindowAttribute(handle, DWMWA_WINDOW_CORNER_PREFERENCE, &corners as *const _ as _, size_of_val(&corners) as u32).is_ok();

		if !is_rounded {
			let round = (16.0 * window.scale_factor()) as i32;
			let region = CreateRoundRectRgn(0, 0, actual.width as i32 + 1, actual.height as i32 + 1, round, round);
			SetWindowRgn(handle, Some(region), true);
		}
	}

	let data = std::env::temp_dir().join(format!("sahur-setup-{}", std::process::id()));
	let mut context = WebContext::new(Some(data.clone()));
	let from_page = proxy.clone();

	let builder = WebViewBuilder::new_with_web_context(&mut context)
		.with_custom_protocol("sahur-setup".to_string(), |_, request| {
			let (kind, body): (&str, &'static [u8]) = match request.uri().path() {
				"/" => ("text/html; charset=utf-8", include_bytes!("../ui/index.html")),
				"/icon.png" => ("image/png", include_bytes!("../../icons/sahur.png")),
				"/400.ttf" => ("font/ttf", include_bytes!("../../../sharedUi/src/commonMain/composeResources/font/sofia_sans_regular.ttf")),
				"/500.ttf" => ("font/ttf", include_bytes!("../../../sharedUi/src/commonMain/composeResources/font/sofia_sans_medium.ttf")),
				"/700.ttf" => ("font/ttf", include_bytes!("../../../sharedUi/src/commonMain/composeResources/font/sofia_sans_bold.ttf")),
				"/800.ttf" => ("font/ttf", include_bytes!("../../../sharedUi/src/commonMain/composeResources/font/sofia_sans_extrabold.ttf")),
				_ => ("text/plain", b""),
			};

			Response::builder().header("Content-Type", kind).body(Cow::Borrowed(body)).unwrap()
		})
		.with_url("sahur-setup://localhost/")
		.with_background_color((26, 27, 29, 255))
		.with_incognito(true)
		.with_focused(true)
		.with_hotkeys_zoom(false)
		.with_navigation_handler(|url| url.starts_with("http://sahur-setup.localhost") || url.starts_with("sahur-setup://"))
		.with_ipc_handler(move |request| {
			let _ = from_page.send_event(Message::FromPage(request.body().clone()));
		});

	#[cfg(windows)]
	let webview = {
		use wry::WebViewBuilderExtWindows;

		builder
			.with_browser_accelerator_keys(false)
			.with_default_context_menus(false)
			.with_additional_browser_args("--disable-background-networking --disable-component-update --disable-sync --no-pings --disable-features=msWebOOUI,msPdfOOUI,msSmartScreenProtection")
			.build(&window)
	};

	#[cfg(target_os = "macos")]
	let webview = builder.with_accept_first_mouse(true).build(&window);

	#[cfg(target_os = "linux")]
	let webview = {
		use tao::platform::unix::WindowExtUnix;
		use wry::WebViewBuilderExtUnix;

		builder.build_gtk(window.default_vbox().unwrap())
	};

	let webview = match webview {
		Ok(webview) => webview,
		Err(e) => {
			system::log(&format!("the window did not start: {e}"));
			return setup;
		}
	};

	let start = greeting(&setup, &chosen, is_uninstall);

	let (options, is_update) = (setup.options, setup.args.update);
	let setup = Arc::new(Mutex::new(setup));
	let is_cancelled = Arc::new(AtomicBool::new(false));
	let shown_by = Instant::now() + Duration::from_secs(6);

	let (mut chosen, mut installed) = (chosen, None::<PathBuf>);
	let (mut webview, mut is_working, mut exit_code) = (Some(webview), false, 2);

	event_loop.run(move |event, _, control_flow| {
		if !matches!(*control_flow, ControlFlow::ExitWithCode(_)) {
			*control_flow = if window.is_visible() { ControlFlow::Wait } else { ControlFlow::WaitUntil(shown_by) };
		}

		let _ = &context;
		let tell = |webview: &Option<wry::WebView>, value: &Value| {
			let _ = webview.as_ref().map(|webview| webview.evaluate_script(&format!("receive({value})")));
		};

		let text = match event {
			Event::NewEvents(StartCause::ResumeTimeReached { .. }) => {
				window.set_visible(true);
				return;
			}
			Event::WindowEvent { event: WindowEvent::CloseRequested, .. } => r#"{"do":"close"}"#.to_string(),
			Event::UserEvent(Message::ToPage(value)) => {
				if let Some(folder) = value.get("chosen").and_then(Value::as_str) {
					chosen = PathBuf::from(folder);
				}

				tell(&webview, &value);
				return;
			}
			Event::UserEvent(Message::Installed(folder, is_launched)) => {
				is_working = false;
				exit_code = 0;
				installed = Some(folder);
				tell(&webview, &json!({ "type": "done", "launched": is_launched }));
				return;
			}
			Event::UserEvent(Message::Ended(value, code)) => {
				is_working = false;
				exit_code = code;

				if code == 2 {
					*control_flow = ControlFlow::ExitWithCode(2);
				} else {
					tell(&webview, &value);
				}

				return;
			}
			Event::UserEvent(Message::FromPage(text)) => text,
			Event::LoopDestroyed => {
				drop(webview.take());

				if let Ok(setup) = setup.try_lock() {
					system::delete_uninstaller(&setup);
				}

				for _ in 0..20 {
					if !data.exists() || std::fs::remove_dir_all(&data).is_ok() {
						break;
					}

					std::thread::sleep(Duration::from_millis(100));
				}

				return;
			}
			_ => return,
		};

		let request: Value = serde_json::from_str(&text).unwrap_or_default();
		let is_ticked = |name: &str| request.get(name).and_then(Value::as_bool).unwrap_or(false);

		match request.get("do").and_then(Value::as_str).unwrap_or_default() {
			"ready" => {
				tell(&webview, &start);
				window.set_visible(true);
				window.set_focus();
			}
			"drag" => {
				let _ = window.drag_window();
			}
			"minimize" => window.set_minimized(true),
			"close" if is_working => is_cancelled.store(true, Ordering::SeqCst),
			"close" => *control_flow = ControlFlow::ExitWithCode(exit_code),
			"log" => system::show_log(),
			"check" => {
				let (proxy, setup, chosen) = (proxy.clone(), setup.clone(), chosen.clone());

				std::thread::spawn(move || {
					let answer = match online::latest() {
						Ok(release) => {
							let mut setup = setup.lock().unwrap();
							setup.release = Some(release);
							greeting(&setup, &chosen, false)
						}
						Err(message) => {
							system::log(&message);
							json!({ "type": "offline", "message": message })
						}
					};

					let _ = proxy.send_event(Message::ToPage(answer));
				});
			}
			"browse" => {
				let proxy = proxy.clone();
				let answer = move |picked: PathBuf| {
					let answer = match folder::choose(&picked) {
						Ok(folder) => json!({ "type": "folder", "folder": folder, "chosen": folder }),
						Err(message) => json!({ "type": "folder", "error": message }),
					};

					let _ = proxy.send_event(Message::ToPage(answer));
				};

				#[cfg(not(target_os = "linux"))]
				{
					#[cfg(windows)]
					let owner = tao::platform::windows::WindowExtWindows::hwnd(&window);
					let start = chosen.clone();

					std::thread::spawn(move || {
						#[cfg(windows)]
						let picked = system::pick_folder(owner, &start);
						#[cfg(target_os = "macos")]
						let picked = system::pick_folder(&start);

						picked.map(answer)
					});
				}

				#[cfg(target_os = "linux")]
				{
					use gtk::prelude::*;
					use tao::platform::unix::WindowExtUnix;

					let dialog = gtk::FileChooserNative::new(None, Some(window.gtk_window()), gtk::FileChooserAction::SelectFolder, None, None);

					if let Some(start) = chosen.ancestors().skip(1).find(|folder| folder.is_dir()) {
						dialog.set_current_folder(start);
					}

					let kept = std::cell::RefCell::new(Some(dialog.clone()));

					dialog.connect_response(move |dialog, response| {
						if response == gtk::ResponseType::Accept {
							dialog.filename().map(&answer);
						}

						kept.take();
					});
					dialog.show();
				}
			}
			"launch" => match system::launch(installed.as_deref().unwrap_or(Path::new(""))) {
				Ok(()) => *control_flow = ControlFlow::ExitWithCode(0),
				Err(message) => tell(&webview, &json!({ "type": "failed", "message": message })),
			},
			action @ ("install" | "uninstall") if !is_working => {
				is_working = true;
				is_cancelled.store(false, Ordering::SeqCst);

				let is_install = action == "install";
				let launches = is_update || is_ticked("launch");
				let deletes_data = is_ticked("data");
				let options = if is_update { options } else { Options { desktop: is_ticked("desktop"), start_menu: is_ticked("startMenu"), startup: is_ticked("startup") } };
				let (proxy, setup, chosen, is_cancelled) = (proxy.clone(), setup.clone(), chosen.clone(), is_cancelled.clone());

				std::thread::spawn(move || {
					#[cfg(windows)]
					unsafe {
						let _ = windows::Win32::System::Com::CoInitializeEx(None, windows::Win32::System::Com::COINIT_APARTMENTTHREADED);
					}

					let mut setup = setup.lock().unwrap();
					let mut last = -1;
					let mut report = |stage: &str, percent: f64| {
						if (percent * 5.0) as i64 != last {
							last = (percent * 5.0) as i64;
							let _ = proxy.send_event(Message::ToPage(json!({ "type": "progress", "stage": stage, "percent": percent })));
						}

						!is_cancelled.load(Ordering::SeqCst)
					};

					let done = if is_install {
						system::install(&mut setup, &chosen, options, &mut report).map(Some)
					} else {
						system::uninstall(&mut setup, deletes_data, &mut |percent| {
							report("Removing the app", percent);
						})
						.map(|()| None)
					};

					let _ = proxy.send_event(match done {
						Ok(Some(folder)) => {
							let is_launched = launches && system::launch(&folder).is_ok();
							Message::Installed(folder, is_launched)
						}
						Ok(None) => Message::Ended(json!({ "type": "done" }), 0),
						Err(Failure::Cancelled) => {
							system::log("cancelled");
							Message::Ended(Value::Null, 2)
						}
						Err(Failure::Message(message)) => {
							system::log(&message);
							Message::Ended(json!({ "type": "failed", "message": message }), 1)
						}
					});
				});
			}
			_ => {}
		}
	})
}
