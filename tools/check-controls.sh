#!/bin/bash
# SPDX-License-Identifier: AGPL-3.0-only
# Opens pages of an app that uses ui-controls and fails when a control on one of them still has Android's own look:
#   ANDROID_SERIAL=emulator-5554 tools/check-controls.sh com.example.app .MainActivity .SettingsActivity
# "Page>Text>Text" taps the texts one after another first. Pages that are not exported are reached that way.
set -u
pkg=${1:?package}; shift
[ $# -gt 0 ] || { echo "name at least one page" >&2; exit 2; }
fail=0; tmp=$(mktemp); trap 'rm -f "$tmp"' EXIT
adb shell setprop log.tag.EtesianControls DEBUG
for page in "$@"; do
    IFS='>' read -ra steps <<< "$page"
    adb shell am force-stop "$pkg"; adb logcat -c
    adb shell am start -W -n "$pkg/${steps[0]}" > /dev/null 2>&1; sleep 1.5
    for text in "${steps[@]:1}"; do
        adb exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n' > "$tmp"
        at=$(TEXT="$text" python3 -c '
import os, re, sys
t = re.escape(os.environ["TEXT"])
for l in open(sys.argv[1], errors="replace"):
    if re.search(r" (text|content-desc)=\"%s\"" % t, l):
        a = list(map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", l).groups()))
        print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2); break' "$tmp")
        [ -n "$at" ] || { echo "FAIL $page: no \"$text\" on the page"; fail=1; continue 2; }
        adb shell input tap $at; sleep 1.5
    done
    seen=$(adb logcat -d -s EtesianControls:D | grep -o 'window .*' | tail -n 200)
    if [ -z "$seen" ]; then echo "FAIL $page: nothing was looked at"; fail=1
    elif grep -q ': stock ' <<< "$seen"; then echo "FAIL $page: $(grep ': stock ' <<< "$seen" | sort -u | tr '\n' ' ')"; fail=1
    else echo "ok   $page"; fi
done
adb shell setprop log.tag.EtesianControls '""'
exit $fail
