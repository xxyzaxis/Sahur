#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."

Version=$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)
Arch=$(uname -m | sed 's/aarch64/arm64/')
Bin=desktopApp/installer/target/release
Apps=desktopApp/build/compose/binaries/main/app
mkdir -p release-out check

(cd desktopApp/installer && cargo test --release --locked && cargo build --release --locked)

if [ "$(uname -s)" = Linux ]; then

	App=$Apps/Sahur
	(cd desktopApp/installer && cargo build --release --locked --no-default-features --bin sahur-setup --target-dir target/plain)
	Both=$(mktemp -d)
	cp "$Bin/sahur-setup" "$Both/window"
	cp desktopApp/installer/target/plain/release/sahur-setup "$Both/plain"
	{ cat tools/desktop/launcher.sh; tar -C "$Both" -cz window plain; } > "$App/bin/sahur-launcher"
	chmod 755 "$App/bin/sahur-launcher"
	cp "$App/bin/sahur-launcher" "release-out/Sahur-linux-$Arch"

	timeout -s TERM 40 "$App/bin/Sahur" > check/first-run.log 2>&1 || true
	[ -s "$App/lib/app/sahur.jsa" ] || { cat check/first-run.log; echo "[pack-unix] the app wrote no class archive" >&2; exit 1; }
	System=linux

else

	App=$Apps/Sahur.app
	cp "$Bin/sahur-setup" "$App/Contents/MacOS/sahur-launcher"
	codesign --force --deep --sign - "$App"
	System=macos

	Other=$([ "$Arch" = arm64 ] && echo x86_64-apple-darwin || echo aarch64-apple-darwin)
	rustup target add "$Other"
	(cd desktopApp/installer && cargo build --release --locked --bin sahur-setup --target "$Other")
	Disk=$(mktemp -d)
	Installer="$Disk/Install Sahur.app/Contents"
	mkdir -p "$Installer/MacOS" "$Installer/Resources"
	lipo -create "$Bin/sahur-setup" "desktopApp/installer/target/$Other/release/sahur-setup" -output "$Installer/MacOS/sahur-setup"

	Icons=$(mktemp -d)/sahur.iconset
	mkdir -p "$Icons"
	for Side in 16 32 128 256; do
		sips -z $Side $Side iosApp/Sources/Assets.xcassets/AppIcon.appiconset/AppIcon.png --out "$Icons/icon_${Side}x$Side.png" > /dev/null
		sips -z $((Side * 2)) $((Side * 2)) iosApp/Sources/Assets.xcassets/AppIcon.appiconset/AppIcon.png --out "$Icons/icon_${Side}x$Side@2x.png" > /dev/null
	done
	iconutil -c icns "$Icons" -o "$Installer/Resources/sahur.icns"

	cat > "$Installer/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>CFBundleExecutable</key>
	<string>sahur-setup</string>
	<key>CFBundleIdentifier</key>
	<string>com.sahur.app.installer</string>
	<key>CFBundleName</key>
	<string>Сахур</string>
	<key>CFBundleDisplayName</key>
	<string>Сахур</string>
	<key>CFBundleIconFile</key>
	<string>sahur</string>
	<key>CFBundlePackageType</key>
	<string>APPL</string>
	<key>CFBundleShortVersionString</key>
	<string>$Version</string>
	<key>CFBundleVersion</key>
	<string>$Version</string>
	<key>LSMinimumSystemVersion</key>
	<string>11.0</string>
	<key>NSHighResolutionCapable</key>
	<true/>
</dict>
</plist>
PLIST
	codesign --force --deep --sign - "$Disk/Install Sahur.app"
	hdiutil create -volname "Сахур" -srcfolder "$Disk" -ov -format UDZO release-out/Sahur-mac.dmg

fi

"$Bin/sahur-pack" "--app=$App" "--version=$Version" "--out=release-out/Sahur-$Version-$System-$Arch.pack"
ls -l release-out
