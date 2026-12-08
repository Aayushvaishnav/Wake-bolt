#!/usr/bin/env bash
set -euo pipefail

APP_ID="com.wakebolt.app"

usage() {
  cat <<'EOF'
Wake Bolt Phase 4 ADB Verification Helper

Usage:
  ./scripts/verify_phase4_adb.sh status       # Check connected device, permissions, battery whitelist, and scheduled alarms
  ./scripts/verify_phase4_adb.sh doze         # Force device into Doze Mode (idle) to test setAlarmClock wake-up
  ./scripts/verify_phase4_adb.sh unidle       # Exit forced Doze Mode
  ./scripts/verify_phase4_adb.sh time-shift   # Send TIME_SET / TIMEZONE_CHANGED test check (requires root/emulator or use Settings UI)
  ./scripts/verify_phase4_adb.sh logs         # Stream Wake Bolt / AlarmManager / Media3 logs
EOF
}

require_adb() {
  if ! command -v adb >/dev/null 2>&1; then
    echo "Error: adb not found in PATH." >&2
    exit 1
  fi
  adb get-state >/dev/null
}

cmd="${1:-status}"
case "$cmd" in
  status)
    require_adb
    echo "=== Connected Devices ==="
    adb devices -l
    echo
    echo "=== Scheduled Alarms for $APP_ID ==="
    adb shell dumpsys alarm | grep -A 10 "$APP_ID" || echo "(No scheduled alarms found)"
    echo
    echo "=== Battery Optimization Whitelist ==="
    adb shell dumpsys deviceidle whitelist | grep "$APP_ID" || echo "(Not whitelisted)"
    echo
    echo "=== AppOps (Exact Alarm / Full Screen Intent) ==="
    adb shell appops get "$APP_ID" SCHEDULE_EXACT_ALARM || true
    adb shell appops get "$APP_ID" USE_FULL_SCREEN_INTENT || true
    ;;
  doze)
    require_adb
    echo "Unplugging simulated battery & forcing Doze Mode..."
    adb shell dumpsys battery unplug
    adb shell dumpsys deviceidle force-idle
    adb shell dumpsys deviceidle get deep
    echo "Lock the phone screen and wait for your alarm to fire."
    ;;
  unidle)
    require_adb
    adb shell dumpsys deviceidle unforce
    adb shell dumpsys battery reset
    echo "Device restored from forced Doze Mode."
    ;;
  logs)
    require_adb
    adb logcat -v time | grep -iE "wakebolt|AlarmRing|AlarmManager|ExoPlayer|LoudnessEnhancer"
    ;;
  *)
    usage
    exit 1
    ;;
esac
