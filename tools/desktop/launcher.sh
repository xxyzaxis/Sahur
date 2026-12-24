#!/bin/sh
{
	Folder=$(mktemp -d "${TMPDIR:-/tmp}/sahur-launcher.XXXXXX") || exit 1
	trap 'rm -rf "$Folder"' EXIT INT TERM
	LC_ALL=C sed '1,/^#PROGRAM$/d' "$0" | tar -xz -C "$Folder" || exit 1
	Program=window
	ldd "$Folder/window" 2>/dev/null | grep -q 'not found' && Program=plain
	"$Folder/$Program" "$@"
	exit $?
}
#PROGRAM
