#!/usr/bin/env python3
"""Rename the app's package / applicationId everywhere.
Usage (from the project root):  python3 tools/rename_package.py com.yourcompany.autopilot
Do this BEFORE the first Play upload; the package name can never change afterwards."""
import os, re, shutil, sys

def _current():
    gradle = os.path.join(os.getcwd(), "app", "build.gradle.kts")
    m = re.search(r'applicationId\s*=\s*"([^"]+)"', open(gradle, encoding="utf-8").read())
    if not m: sys.exit("Run this from the project root (app/build.gradle.kts not found).")
    return m.group(1)

OLD = _current()
if len(sys.argv) != 2:
    sys.exit(__doc__)
NEW = sys.argv[1].strip().lower()
if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*){2,}", NEW):
    sys.exit("Use a name like com.mycompany.autopilot (lowercase, at least 3 parts, letters/digits/underscore).")
if NEW == OLD:
    sys.exit("Same as the current name.")

root = os.getcwd()
changed = 0
TEXT = (".kt", ".kts", ".xml", ".md", ".pro", ".properties", ".txt", ".json", ".gradle", ".py", ".example")
for dirpath, dirs, files in os.walk(root):
    dirs[:] = [d for d in dirs if d not in ("build", ".gradle", ".git", ".idea")]
    for f in files:
        if not f.endswith(TEXT) or f == "rename_package.py": continue
        path = os.path.join(dirpath, f)
        try:
            s = open(path, encoding="utf-8").read()
        except Exception:
            continue
        if OLD in s:
            open(path, "w", encoding="utf-8").write(s.replace(OLD, NEW))
            changed += 1

# move the source directory
old_dir = os.path.join(root, "app", "src", "main", "java", *OLD.split("."))
new_dir = os.path.join(root, "app", "src", "main", "java", *NEW.split("."))
if os.path.isdir(old_dir):
    os.makedirs(os.path.dirname(new_dir), exist_ok=True)
    shutil.move(old_dir, new_dir)
    p = os.path.dirname(old_dir)
    base = os.path.join(root, "app", "src", "main", "java")
    while p != base and os.path.isdir(p) and not os.listdir(p):
        os.rmdir(p); p = os.path.dirname(p)

left = []
for dirpath, dirs, files in os.walk(root):
    dirs[:] = [d for d in dirs if d not in ("build", ".gradle", ".git", ".idea")]
    for f in files:
        if f.endswith(TEXT) and f != "rename_package.py":
            try:
                if "yourname" in open(os.path.join(dirpath, f), encoding="utf-8").read(): left.append(f)
            except Exception: pass
print(f"Renamed to {NEW}: {changed} files updated.")
if left: print("Still mention 'yourname':", ", ".join(sorted(set(left))))
print("Next: Android Studio > File > Sync, then Build > Clean Project.")
