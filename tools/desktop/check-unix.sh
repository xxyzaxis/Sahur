#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p check

Pack=$(ls "$PWD"/release-out/*.pack)
Version=$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)
Log="${TMPDIR:-/tmp}/sahur-setup.log"

if [ "$(uname -s)" = Linux ]; then
	eval "$(dbus-launch --sh-syntax)"
	export DBUS_SESSION_BUS_ADDRESS
	Launcher=$PWD/release-out/Sahur-linux-$(uname -m | sed 's/aarch64/arm64/')
	Target=$HOME/.local/opt/Sahur
	Program=$Target/bin/Sahur
	Data=$HOME/.local/share/sahur
	Shot() { import -window root "check/$1.png" && [ "$(identify -format %k "check/$1.png")" -gt 200 ]; }
else
	Disk=$(mktemp -d)
	mkdir "$Disk/mounted"
	hdiutil attach -quiet -nobrowse -readonly -mountpoint "$Disk/mounted" release-out/Sahur-mac.dmg
	cp -R "$Disk/mounted/Install Sahur.app" "$Disk/"
	hdiutil detach -quiet "$Disk/mounted"
	codesign --verify --deep --strict "$Disk/Install Sahur.app"
	Launcher="$Disk/Install Sahur.app/Contents/MacOS/sahur-setup"
	lipo "$Launcher" -verify_arch x86_64 arm64
	Target=/Applications/Sahur.app
	Program=$Target/Contents/MacOS/Sahur
	Data="$HOME/Library/Application Support/Sahur"
	Shot() { screencapture -x "check/$1.png" || true; }
fi

Fail() { echo "[check-unix] $1" >&2; tail -40 "$Log" >&2 || true; Shot failed || true; exit 1; }
Running() { pgrep -f "$Program" > /dev/null; }
Wait() { for _ in $(seq 60); do Running && return 0; sleep .5; done; Fail "the app did not start"; }

"$Launcher" "--file=$Pack" & Window=$!
sleep 8
Shot launcher || Fail "the launcher window is empty"
kill -0 $Window 2> /dev/null || Fail "the launcher window closed by itself"
pkill -f -- "--file=$Pack" || true
sleep 2

"$Launcher" "--file=$Pack" --silent --launch || Fail "installing failed"
Wait
sleep 15
Running || Fail "the app closed by itself"
Shot app || Fail "the app's window is empty"
[ -f "$Target/sahur-install.json" ] || Fail "nothing is installed in $Target"

sed -i.old "s/\"version\": \"$Version\"/\"version\": \"0.0.1\"/" "$Target/sahur-install.json"
rm -f "$Target/sahur-install.json.old"
Old=$(pgrep -f "$Program" | head -1)
"$Launcher" "--file=$Pack" --silent --update --launch || Fail "updating failed"
Wait
sleep 6
grep -q "\"version\": \"$Version\"" "$Target/sahur-install.json" || Fail "the update left the old version"
! kill -0 "$Old" 2> /dev/null || Fail "the update left the old app running"

"$Launcher" --uninstall --silent || Fail "uninstalling failed"
[ ! -e "$Program" ] || Fail "uninstalling left the app"
! Running || Fail "uninstalling left the app running"
[ -d "$Data" ] || Fail "uninstalling deleted the user's data"
ls -A "$(dirname "$Target")"
cat "$Log"

if [ "$(uname -s)" = Linux ]; then
	desktopApp/installer/target/plain/release/sahur-setup "--file=$Pack" --silent || Fail "the plain launcher did not install"
	desktopApp/installer/target/plain/release/sahur-setup --uninstall --silent || Fail "the plain launcher did not uninstall"
fi
echo "installed, opened, updated and uninstalled"
