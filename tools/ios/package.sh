#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../iosApp"

xcodegen generate
xcodebuild -project Sahur.xcodeproj -target Sahur -configuration Release -sdk iphoneos \
	SYMROOT="$PWD/build" CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" build | tail -30

App=build/Release-iphoneos/Sahur.app
[ -d "$App/PlugIns/SahurWidget.appex" ] || { echo "[package] the widget is not in the app" >&2; exit 1; }
codesign --force --sign - --entitlements Sahur.entitlements "$App/PlugIns/SahurWidget.appex"
codesign --force --sign - --entitlements Sahur.entitlements "$App"
codesign -d --entitlements - "$App" 2>&1 | grep -q group.com.sahur.app

rm -rf Payload
mkdir -p Payload ../release-out
cp -R "$App" Payload/
zip -qry ../release-out/Sahur.ipa Payload
ls -l ../release-out/Sahur.ipa
