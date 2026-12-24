#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."

sudo chmod 666 /dev/kvm
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
Tools=$ANDROID_HOME/cmdline-tools/latest/bin
export PATH="$Tools:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
(yes || true) | sdkmanager --install emulator "system-images;android-34;google_apis;x86_64" > /dev/null
echo no | avdmanager create avd --force -n phone -k "system-images;android-34;google_apis;x86_64" -d pixel_6
emulator -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 3072 > check/emulator.log 2>&1 &
timeout 120 adb wait-for-device
timeout 300 adb shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'
adb shell settings put global window_animation_scale 1

Build=$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1)
App=$("$Build/aapt2" dump packagename check/app.apk)
sudo apt-get install -y ffmpeg > /dev/null
for Item in "Static Bloom:The Low Tides:steelblue:220" "Second Sunrise:Juno Reyes:seagreen:330" "Copper Wire:Mira Voss:darkgoldenrod:440"; do
	IFS=: read -r Name Artist Color Pitch <<< "$Item"
	ffmpeg -v error -y -f lavfi -i "sine=frequency=$Pitch:duration=90" -f lavfi -i "color=$Color:s=600x600:d=1" -map 0 -map 1 -c:a libmp3lame -c:v mjpeg -disposition:v attached_pic -metadata title="$Name" -metadata artist="$Artist" -metadata album="$Name" "/tmp/$Name.mp3"
	adb push "/tmp/$Name.mp3" /sdcard/Music/ > /dev/null
done
adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null || true

adb install -g check/app.apk
Shot() { adb exec-out screencap -p > "check/$1.png"; }
Alive() { adb shell pidof "$App" > /dev/null || { adb logcat -d -b crash | tail -60; echo "[check] the app is gone after $1" >&2; exit 1; }; }
Find() {
	adb shell uiautomator dump /sdcard/view.xml > /dev/null 2>&1 || return 1
	adb shell cat /sdcard/view.xml | python3 -c '
import re, sys
import xml.etree.ElementTree as T
Nodes = [(Node.get("text", ""), Node.get("content-desc", ""), Node.get("bounds")) for Node in T.fromstring(sys.stdin.read()).iter("node")]
Wanted = sys.argv[1].lower()
for Same in (lambda Text: Text.lower() == Wanted, lambda Text: Wanted in Text.lower()):
	for Text, Label, Bounds in Nodes:
		Left, Top, Right, Bottom = map(int, re.findall(r"\d+", Bounds))
		if (Same(Text) or Same(Label)) and Right > Left and Bottom > Top:
			print((Left + Right) // 2, (Top + Bottom) // 2)
			sys.exit()
sys.exit(1)' "$1"
}
Tap() {
	for _ in 1 2 3 4 5 6; do
		if Place=$(Find "$1"); then adb shell input tap $Place; sleep "${2:-2}"; return 0; fi
		sleep 2
	done
	echo "[check] nothing reads '$1'"
	Shot "missing-$1"
	return 1
}

adb shell monkey -p "$App" -c android.intent.category.LAUNCHER 1 > /dev/null
sleep 20
Shot 1-home
Alive launching
Tap Library 4 || true
Shot 2-library
Alive "the library"
if Tap "Second Sunrise" 6; then
	Shot 3-playing
	Tap "Second Sunrise" 1 || true
	Size=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
	Wide=${Size%x*}
	Tall=${Size#*x}
	adb shell input tap $((Wide * 3 / 10)) $((Tall * 88 / 100))
	sleep 4
	Shot 4-player
	adb shell input swipe $((Wide * 8 / 10)) $((Tall * 4 / 10)) $((Wide * 1 / 10)) $((Tall * 4 / 10)) 250
	sleep 3
	Shot 5-next
	adb shell input swipe $((Wide / 2)) $((Tall * 8 / 10)) $((Wide / 2)) $((Tall * 3 / 10)) 300
	sleep 2
	Shot 6-lyrics
	adb shell input swipe $((Wide / 2)) $((Tall * 3 / 10)) $((Wide / 2)) $((Tall * 9 / 10)) 300
	sleep 2
	adb shell input swipe $((Wide / 2)) $((Tall * 3 / 10)) $((Wide / 2)) $((Tall * 9 / 10)) 200
	sleep 3
	Shot 7-closed
	Alive "the player"
fi
Tap Home 3 || true
Tap Settings 4 || true
Shot 8-settings
Tap General 4 || true
if Tap "Add to home screen" 4; then
	Shot 9-widget-asked
	Tap "Add to home screen" 4 || true
	adb shell input keyevent HOME
	sleep 6
	Shot 10-widget
	if Place=$(Find "Next"); then adb shell input tap $Place; sleep 5; Shot 12-widget-next; fi
	adb shell cmd statusbar expand-notifications
	sleep 2
	Shot 11-notification
fi
Alive "the widget"
adb logcat -d -b crash | grep -A20 "$App" && { echo "[check] something crashed" >&2; exit 1; }
adb emu kill || true
echo "the app stayed up"
