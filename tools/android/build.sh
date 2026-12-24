#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p release-out check

sudo apt-get update > /dev/null
sudo apt-get install -y libclang-dev > /dev/null
LIBCLANG_PATH=$(dirname "$(find /usr/lib/llvm-*/lib -name "libclang*.so*" | sort -V | tail -1)")
export LIBCLANG_PATH

Version=$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)
{
	echo "default_web_client_id=${DEFAULT_WEB_CLIENT_ID:-}"
	echo "drive_appauth_client_id=${DRIVE_APPAUTH_CLIENT_ID:-}"
	echo "drive_appauth_client_secret=${DRIVE_APPAUTH_CLIENT_SECRET:-}"
} > local.properties

if [ -z "${SIGNING_KEY:-}" ]; then
	echo "::warning::ANDROID_SIGNING_KEY is not set, so the apps in check/unsigned still need a signature"
	./gradlew :app:testDebugUnitTest :app:assembleRelease --no-daemon
	mkdir -p check/unsigned
	cp app/build/outputs/apk/release/*-unsigned.apk check/unsigned/
	keytool -genkeypair -keystore "$RUNNER_TEMP/check.p12" -storepass checking -alias check -keyalg RSA -validity 2 -dname CN=check
	"$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1)/apksigner" sign --ks "$RUNNER_TEMP/check.p12" --ks-pass pass:checking \
		--out check/app.apk check/unsigned/app-universal-release-unsigned.apk
	exit 0
fi

Store="$RUNNER_TEMP/release.p12"
trap 'rm -f "$Store"' EXIT
Password=${SIGNING_KEY%%:*}
echo "::add-mask::$Password"
echo "${SIGNING_KEY#*:}" | base64 --decode > "$Store"
./gradlew :app:testDebugUnitTest :app:assembleRelease --no-daemon \
	-Pandroid.injected.signing.store.file="$Store" -Pandroid.injected.signing.store.password="$Password" \
	-Pandroid.injected.signing.key.alias=sahur -Pandroid.injected.signing.key.password="$Password"

for Abi in arm64-v8a armeabi-v7a x86_64; do
	cp "app/build/outputs/apk/release/app-$Abi-release.apk" "release-out/Sahur-$Version-android-$Abi.apk"
done
cp app/build/outputs/apk/release/app-universal-release.apk release-out/Sahur.apk
cp release-out/Sahur.apk check/app.apk
ls -l release-out
