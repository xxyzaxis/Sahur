#!/usr/bin/env bash
# Turns the desktop app's jpackage folder into a real Sahur-x86_64.AppImage (docs 25, R3 / T2.6).
#
# Compose's TargetFormat.AppImage is jpackage's "app-image": a folder with bin/Sahur and lib/, not an
# .AppImage file. This wraps that folder with appimagetool, which is what Spotube ships on Linux.
#
#   ./gradlew -Psahur.desktop=true :desktopApp:createDistributable
#   tools/desktop/make-appimage.sh            # → desktopApp/build/appimage/Sahur-<arch>.AppImage
#
# Needs appimagetool on PATH (https://github.com/AppImage/appimagetool/releases) and runs on Linux.
set -euo pipefail

cd "$(dirname "$0")/../.."

APP_DIR="desktopApp/build/compose/binaries/main/app/Sahur"
OUT_DIR="desktopApp/build/appimage"
ARCH="$(uname -m)"

[ -x "$APP_DIR/bin/Sahur" ] || {
  echo "No $APP_DIR/bin/Sahur: run ./gradlew -Psahur.desktop=true :desktopApp:createDistributable first" >&2
  exit 1
}
command -v appimagetool >/dev/null || { echo "appimagetool is not on PATH" >&2; exit 1; }

rm -rf "$OUT_DIR/Sahur.AppDir"
mkdir -p "$OUT_DIR/Sahur.AppDir/usr"
cp -a "$APP_DIR/." "$OUT_DIR/Sahur.AppDir/usr/"

cat > "$OUT_DIR/Sahur.AppDir/AppRun" <<'RUN'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
exec "$HERE/usr/bin/Sahur" "$@"
RUN
chmod +x "$OUT_DIR/Sahur.AppDir/AppRun"

# %u and the MimeType: sahur:// links open the AppImage once an integrator (appimaged,
# AppImageLauncher) installs this entry. Without one, the app registers itself at first run (UrlScheme).
cat > "$OUT_DIR/Sahur.AppDir/sahur.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=Sahur
Comment=Music player over your Spotify library
Exec=Sahur %u
Icon=sahur
Categories=AudioVideo;Audio;Player;
MimeType=x-scheme-handler/sahur;
DESKTOP

# The launcher icon jpackage put in the folder, if any; appimagetool insists on one.
ICON="$(find "$APP_DIR" -name '*.png' | head -n 1 || true)"
if [ -n "$ICON" ]; then
  cp "$ICON" "$OUT_DIR/Sahur.AppDir/sahur.png"
else
  # A 1×1 transparent PNG, so the tool runs; replace with the real icon (T2.6).
  printf '\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01\x08\x06\x00\x00\x00\x1f\x15\xc4\x89\x00\x00\x00\rIDATx\x9cc\xf8\x0f\x00\x00\x01\x01\x00\x05\x18\xd8N\x00\x00\x00\x00IEND\xaeB`\x82' > "$OUT_DIR/Sahur.AppDir/sahur.png"
fi

ARCH="$ARCH" appimagetool "$OUT_DIR/Sahur.AppDir" "$OUT_DIR/Sahur-$ARCH.AppImage"
ls -l "$OUT_DIR/Sahur-$ARCH.AppImage"
