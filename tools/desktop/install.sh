#!/bin/sh
{
	set -eu
	Base=https://github.com/xxyzaxis/Sahur/releases/latest/download
	Folder=$(mktemp -d "${TMPDIR:-/tmp}/sahur-install.XXXXXX")
	trap 'rm -rf "$Folder"' EXIT INT TERM

	case "$(uname -s)" in
		Linux)
			case "$(uname -m)" in
				x86_64|amd64) File=Sahur-linux-x86_64 ;;
				aarch64|arm64) File=Sahur-linux-arm64 ;;
				*) echo "[Sahur] There is no build for this processor." >&2; exit 1 ;;
			esac
			curl -fL --progress-bar "$Base/$File" -o "$Folder/sahur"
			chmod 755 "$Folder/sahur"
			"$Folder/sahur" "$@"
			;;
		Darwin)
			curl -fL --progress-bar "$Base/Sahur-mac.dmg" -o "$Folder/sahur.dmg"
			mkdir "$Folder/disk"
			hdiutil attach -quiet -nobrowse -readonly -mountpoint "$Folder/disk" "$Folder/sahur.dmg"
			cp -R "$Folder/disk/Install Sahur.app" "$Folder/"
			hdiutil detach -quiet "$Folder/disk"
			"$Folder/Install Sahur.app/Contents/MacOS/sahur-setup" "$@"
			;;
		*)
			echo "[Sahur] For Windows, download Sahur.exe: $Base/Sahur.exe" >&2
			exit 1
			;;
	esac
	exit
}
