#!/usr/bin/env bash
set -euo pipefail

package="com.ridecompanion.app"
activity="${package}/.LauncherPreviewActivity"
output="artifacts/emulator-screenshots"
mkdir -p "$output"

validate_png() {
  local screenshot="$1"
  python - "$screenshot" <<'PY'
import struct
import sys
from pathlib import Path

path = Path(sys.argv[1])
data = path.read_bytes()
if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n":
    raise SystemExit(f"Invalid PNG screenshot: {path}")
width, height = struct.unpack(">II", data[16:24])
if width < 1 or height < 1:
    raise SystemExit(f"Empty screenshot dimensions: {path}")
PY
}

reset_display() {
  adb shell wm size reset >/dev/null 2>&1 || true
  adb shell wm density reset >/dev/null 2>&1 || true
}
trap reset_display EXIT
adb wait-for-device
adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null

capture() {
  local name="$1"
  local screen="$2"
  local size="$3"
  local dark="$4"
  local text_scale="$5"
  local offline="$6"
  local language="${7:-en}"
  local scroll="${8:-false}"

  adb shell wm size "$size"
  adb shell wm density 160
  adb shell am force-stop "$package"
  local launch_result
  launch_result="$(adb shell am start -W -n "$activity" \
    --es preview_screen "$screen" \
    --ez preview_dark "$dark" \
    --ef preview_text_scale "$text_scale" \
    --ez preview_offline "$offline" \
    --es preview_language "$language")"
  if ! grep -q 'Status: ok' <<<"$launch_result"; then
    echo "Could not launch preview screen '$screen': $launch_result" >&2
    exit 1
  fi
  sleep 1
  if [[ "$scroll" == "true" ]]; then
    adb shell input swipe 240 580 240 260 350
    sleep 1
  fi
  local screenshot="$output/${name}.png"
  adb exec-out screencap -p > "$screenshot"
  validate_png "$screenshot"
}

pull_launcher_shell_capture() {
  local name="$1"
  local screenshot="$output/${name}.png"
  adb pull "/sdcard/Pictures/RideCompanionQA/${name}.png" "$screenshot" >/dev/null
  validate_png "$screenshot"
}

capture home-800x480-light home 800x480 false 1.0 false
capture home-1024x600-large-text home 1024x600 false 1.4 false
capture home-800x480-max-text home 800x480 false 1.45 false
capture home-1280x800-dark home 1280x800 true 1.0 false
capture home-1280x800-spanish home 1280x800 false 1.0 false es
capture music-search-1280x800 music 1280x800 false 1.0 false
capture music-offline-1280x800 music 1280x800 false 1.0 true
capture now-playing-1280x800 now-playing 1280x800 false 1.0 false
capture karaoke-1280x800-dark karaoke 1280x800 true 1.0 false
capture comfort-1280x800 comfort 1280x800 false 1.0 false
capture games-1280x800 games 1280x800 false 1.0 false
capture info-1280x800 info 1280x800 false 1.0 false
capture wifi-800x480 wifi 800x480 false 1.0 false
capture wifi-1280x800-dark wifi 1280x800 true 1.0 false
capture rest-mode-1280x800 rest 1280x800 true 1.0 false
capture driver-console-480x800 driver 480x800 false 1.0 false
capture driver-karaoke-settings-480x800 driver-connect 480x800 false 1.0 false
capture driver-karaoke-timing-480x800 driver-connect 480x800 false 1.0 false en true

# These captures come from MainActivityResponsiveShellScreenshotTest, which launches
# MainActivity and screenshots its integrated tab content, responsive navigation, and media UI.
pull_launcher_shell_capture launcher-shell-800x480-light
pull_launcher_shell_capture launcher-shell-800x480-large-text
pull_launcher_shell_capture launcher-shell-1024x600-dark
pull_launcher_shell_capture launcher-shell-1024x600-large-text
pull_launcher_shell_capture driver-tablet-settings
