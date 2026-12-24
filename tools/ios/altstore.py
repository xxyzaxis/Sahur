import datetime
import json
import os
import plistlib
import sys
import zipfile

Version, File = sys.argv[1:3]
Info = plistlib.loads(zipfile.ZipFile(File).read("Payload/Sahur.app/Info.plist"))
Icon = "https://raw.githubusercontent.com/xxyzaxis/Sahur/main/iosApp/Sources/Assets.xcassets/AppIcon.appiconset/AppIcon.png"
Notes = open("RELEASE_NOTES.md", encoding="utf-8").read().strip()

print(json.dumps({
	"name": "Сахур",
	"identifier": "com.sahur.source",
	"subtitle": "All your music in one place",
	"iconURL": Icon,
	"website": "https://github.com/xxyzaxis/Sahur",
	"tintColor": "22E06B",
	"apps": [{
		"name": "Сахур",
		"bundleIdentifier": Info["CFBundleIdentifier"],
		"developerName": "xxyzaxis",
		"subtitle": "All your music in one place",
		"localizedDescription": "Your own files, Spotify library and YouTube Music in one player.",
		"iconURL": Icon,
		"tintColor": "22E06B",
		"category": "entertainment",
		"versions": [{
			"version": Info["CFBundleShortVersionString"],
			"buildVersion": Info["CFBundleVersion"],
			"date": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
			"localizedDescription": Notes,
			"downloadURL": f"https://github.com/xxyzaxis/Sahur/releases/download/v{Version}/Sahur.ipa",
			"size": os.path.getsize(File),
			"minOSVersion": Info["MinimumOSVersion"],
		}],
		"appPermissions": {
			"entitlements": ["com.apple.security.application-groups"],
			"privacy": {Key: Text for Key, Text in Info.items() if Key.endswith("UsageDescription")},
		},
	}],
	"news": [],
}, ensure_ascii=False, indent=2))
