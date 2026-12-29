#!/usr/bin/env python3
"""Builds a free landing page + privacy page into docs/ for GitHub Pages.
Usage: python3 tools/make_site.py --repo OWNER/REPO --name "Your Name" --email you@example.com
Then on GitHub: Settings > Pages > Deploy from branch > main > /docs."""
import argparse, datetime, os, re, sys
try:
    import markdown
except ImportError:
    sys.exit("Run: pip install markdown")

ap = argparse.ArgumentParser()
ap.add_argument("--repo", required=True, help="GitHub OWNER/REPO that hosts the releases")
ap.add_argument("--name", required=True)
ap.add_argument("--email", required=True)
ap.add_argument("--date", default=f"{datetime.date.today().day} {datetime.date.today():%B %Y}")
a = ap.parse_args()
here = os.path.dirname(os.path.abspath(__file__))
docs = os.path.join(here, "..", "docs")
os.makedirs(docs, exist_ok=True)

CSS = """:root{color-scheme:light dark;--bg:#fbfaff;--fg:#14122c;--mut:#5b5880;--acc:#4a3ad2;--card:#fff}
@media (prefers-color-scheme:dark){:root{--bg:#10102a;--fg:#ececff;--mut:#b8b6d8;--acc:#9a8dff;--card:#1b1940}}
body{margin:0;background:var(--bg);color:var(--fg);font:16px/1.65 system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
main{max-width:760px;margin:0 auto;padding:32px 20px 64px}h1{font-size:2.2rem;margin:.2em 0}h2{margin-top:2rem;color:var(--acc)}
a{color:var(--acc)}.btn{display:inline-block;background:var(--acc);color:#fff;padding:14px 22px;border-radius:14px;text-decoration:none;font-weight:600}
.card{background:var(--card);border-radius:16px;padding:16px 20px;margin:16px 0}small,em{color:var(--mut)}"""

def page(title, body):
    return f'<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>{title}</title><style>{CSS}</style></head><body><main>{body}</main></body></html>'

src = open(os.path.join(here, "..", "PRIVACY_POLICY.md"), encoding="utf-8").read()
src = src.replace("[fill in date before publishing]", a.date).replace("[your name / company]", a.name).replace("[your email address]", a.email)
if re.search(r"\[[^\]]*(fill|your)[^\]]*\]", src):
    sys.exit("Placeholders are still left in PRIVACY_POLICY.md")
open(os.path.join(docs, "privacy.html"), "w", encoding="utf-8").write(page("All on App - Privacy Policy", markdown.markdown(src, extensions=["extra"]) + '<p><a href="index.html">Back</a></p>'))

rel = f"https://github.com/{a.repo}/releases/latest"
home = f"""<h1>All on App</h1><p><strong>Your whole day, one app.</strong> Plan, workouts, habits, tasks, alarms and voice. Free for Android.</p>
<p><a class="btn" href="{rel}">Download the latest APK</a></p>
<div class="card"><h2 style="margin-top:0">Install in 4 steps</h2><ol>
<li>Open the download link on your Android phone and download the <code>.apk</code> file.</li>
<li>Open the file. If Android asks, allow your browser (or Files app) to "install unknown apps".</li>
<li>Tap Install. If Play Protect warns that the app is unrecognised, choose "More details" then "Install anyway". The app is new and not on the Play Store.</li>
<li>Open All on App and answer the short setup questions.</li></ol>
<p><small>Updates: Settings &gt; About &gt; Check for updates, or install the new APK over the old one. Your data stays.</small></p></div>
<div class="card"><h2 style="margin-top:0">Privacy</h2><p>Your data stays on your phone. No account, no tracking. <a href="privacy.html">Read the privacy policy</a>.</p></div>
<p><small>Contact: <a href="mailto:{a.email}">{a.email}</a> &middot; &copy; {datetime.date.today().year} {a.name}. All rights reserved.</small></p>"""
open(os.path.join(docs, "index.html"), "w", encoding="utf-8").write(page("All on App - free Android app", home))
print("Wrote docs/index.html and docs/privacy.html")
print(f"Privacy URL to use: https://{a.repo.split('/')[0].lower()}.github.io/{a.repo.split('/')[1]}/privacy.html")
