#!/usr/bin/env bash
# Run in one Bash process. android-emulator-runner splits its script by newline.
set -euo pipefail
signing_status="$1"
adb shell svc wifi disable
adb shell svc data disable
if [[ "$signing_status" == compatible ]]; then
    adb install baseline/app-debug.apk
    adb shell am start -n com.velaelina.cards.debug/com.velaelina.cards.MainActivity
    adb shell am force-stop com.velaelina.cards.debug
    adb shell run-as com.velaelina.cards.debug mkdir -p shared_prefs
    adb shell "run-as com.velaelina.cards.debug sh -c 'cat > shared_prefs/vela_progress.xml'" < scripts/update_fixture.xml
    adb install -r app/build/outputs/apk/debug/app-debug.apk
    adb shell run-as com.velaelina.cards.debug cat shared_prefs/vela_progress.xml | grep 'parts.proa'
    echo 'Emulator in-place installation preserved fixture file' >> update-compatibility.txt
    adb shell pm clear com.velaelina.cards.debug
else
    echo 'B01 blocked: prior certificate unavailable or incompatible; no destructive reinstall for user' >> update-compatibility.txt
fi
# Continue collecting the compact scenario report even if the default suite fails;
# both exit codes remain mandatory and fail this step at the end.
default_status=0
compact_status=0
gradle --no-daemon :app:connectedDebugAndroidTest || default_status=$?
mkdir -p qa-reports/default
if [[ -d app/build/reports/androidTests/connected ]]; then
    cp -r app/build/reports/androidTests/connected/. qa-reports/default/
fi
adb shell wm size 720x1280
adb shell wm density 320
adb shell settings put system font_scale 1.3
restore_display() {
    adb shell wm size reset || true
    adb shell wm density reset || true
    adb shell settings put system font_scale 1.0 || true
}
trap restore_display EXIT
gradle --no-daemon :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.velaelina.cards.AdaptiveNavigationTest || compact_status=$?
mkdir -p qa-reports/compact
if [[ -d app/build/reports/androidTests/connected ]]; then
    cp -r app/build/reports/androidTests/connected/. qa-reports/compact/
fi
printf 'Default Android tests exit=%s; compact Android tests exit=%s\n' "$default_status" "$compact_status"
[[ "$default_status" == 0 && "$compact_status" == 0 ]]
