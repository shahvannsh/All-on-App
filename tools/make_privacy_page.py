#!/usr/bin/env python3
"""Builds a ready-to-host privacy_policy.html from PRIVACY_POLICY.md.
Usage: python3 tools/make_privacy_page.py --name "Your Name" --email you@example.com [--date "9 October 2026"]
Host the HTML anywhere public (GitHub Pages, Netlify drop, your website) and paste that URL in Play Console."""
import argparse, datetime, html, os, re, sys
try:
    import markdown
except ImportError:
    sys.exit("Run: pip install markdown")

ap = argparse.ArgumentParser()
ap.add_argument("--name", required=True)
ap.add_argument("--email", required=True)
ap.add_argument("--date", default=datetime.date.today().strftime("%-d %B %Y"))
a = ap.parse_args()

here = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(here, "..", "PRIVACY_POLICY.md"), encoding="utf-8").read()
src = src.replace("[fill in date before publishing]", a.date).replace("[your name / company]", a.name).replace("[your email address]", a.email)
if re.search(r"\[[^\]]*(fill|your)[^\]]*\]", src):
    sys.exit("Placeholders are still left in PRIVACY_POLICY.md")
body = markdown.markdown(src, extensions=["extra"])
page = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Autopilot - Privacy Policy</title>
<style>
:root{{color-scheme:light dark;--bg:#fbfaff;--fg:#14122c;--mut:#5b5880;--acc:#4a3ad2}}
@media (prefers-color-scheme:dark){{:root{{--bg:#10102a;--fg:#ececff;--mut:#b8b6d8;--acc:#9a8dff}}}}
body{{margin:0;background:var(--bg);color:var(--fg);font:16px/1.65 system-ui,-apple-system,Segoe UI,Roboto,sans-serif}}
main{{max-width:760px;margin:0 auto;padding:32px 20px 64px}}
h1{{font-size:2rem;margin:0 0 4px}} h2{{margin-top:2rem;color:var(--acc)}} em{{color:var(--mut)}} a{{color:var(--acc)}}
</style></head><body><main>
{body}
</main></body></html>"""
out = os.path.join(here, "..", "privacy_policy.html")
open(out, "w", encoding="utf-8").write(page)
print("Wrote", os.path.abspath(out))
