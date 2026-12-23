import re
import subprocess
import sys
from pathlib import Path

if len(sys.argv) != 5:
    sys.exit("usage: rename-app.py <OldName> <NewName> <old.package.id> <new.package.id>")

old, new, old_pkg, new_pkg = sys.argv[1:]

if not re.fullmatch(r"[A-Z][A-Za-z0-9]*", new):
    sys.exit("NewName must be ASCII letters and digits, starting with a capital")
if len(new_pkg.split(".")) != len(old_pkg.split(".")):
    sys.exit("the new package must have as many segments as the old one")

pairs = [(old_pkg.replace(".", sep), new_pkg.replace(".", sep)) for sep in "./_"]
pairs += [(old, new), (old.lower(), new.lower()), (old.upper(), new.upper())]
keep = {"NOTICE.md", "scripts/rename-app.py"}


def swap(text):
    for a, b in pairs:
        text = text.replace(a, b)
    return text


files = subprocess.check_output(["git", "ls-files", "-z"], text=True).split("\0")
for name in filter(None, files):
    path = Path(name)
    if name in keep or not path.is_file():
        continue
    data = path.read_bytes()
    if b"\0" not in data:
        text = data.decode("utf-8")
        changed = swap(text)
        if changed != text:
            path.write_bytes(changed.encode("utf-8"))
    target = Path(swap(name))
    if target != path:
        target.parent.mkdir(parents=True, exist_ok=True)
        subprocess.check_call(["git", "mv", name, str(target)])
