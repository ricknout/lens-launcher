#!/usr/bin/env bash
# Taps the on-screen element whose text or content description is exactly $1.
# Uses the device in $ANDROID_SERIAL when several are connected. Exits 1 if nothing matches.
set -euo pipefail
label="$1"
dump="$(mktemp -t lens-ui).xml"
adb shell uiautomator dump /sdcard/lens-ui.xml >/dev/null
adb pull /sdcard/lens-ui.xml "$dump" >/dev/null 2>&1
point=$(python3 - "$dump" "$label" <<'PY'
import html, re, sys
xml = open(sys.argv[1], encoding="utf-8").read()
want = sys.argv[2]
matches = []
for node in re.finditer(r"<node [^>]*>", xml):
    attrs = dict(re.findall(r'([\w-]+)="([^"]*)"', node.group(0)))
    if want in (html.unescape(attrs.get("text", "")), html.unescape(attrs.get("content-desc", ""))):
        matches.append(attrs)
# Prefer a clickable match (a row or button) over plain text with the same label, such as a page title.
matches.sort(key=lambda a: a.get("clickable") != "true")
if matches:
    l, t, r, b = map(int, re.findall(r"\d+", matches[0]["bounds"]))
    print((l + r) // 2, (t + b) // 2)
PY
)
rm -f "$dump"
if [ -z "$point" ]; then
  echo "No element labeled '$label' on screen" >&2
  exit 1
fi
adb shell input tap $point
echo "Tapped '$label' at $point"
