#!/bin/bash
A=es.telealdia.app; L=com.google.android.tvlauncher; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.8; done; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
trabajo(){ echo "TRABAJO $1: $(adb shell dumpsys jobscheduler | grep -E "$A/.Trabajo" | sort -u | head -3 | tr '\n' ' ')"; }
adb install anterior.apk; adb install vieja/*.apk; sleep 15
adb shell am start -n $A/.MainActivity --ei seccion 3 2>/dev/null; adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10; trabajo "version publicada"
adb install -r TeleAlDia.apk; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 8; trabajo "version nueva"
adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; sleep 2; t DPAD_DOWN DPAD_CENTER; sleep 2
adb shell pm disable-user --user 0 $L; sleep 25; t HOME; sleep 3; quien "inicio"
adb reboot; sleep 10; adb wait-for-device; for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 25
quien "tras reiniciar"; trabajo "tras reiniciar, sin abrir la app"; foto 1-tras-reiniciar
echo "forzar: $(adb shell cmd jobscheduler run -f $A 7)"; sleep 8
t DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_LEFT; foto 2-aviso; t DPAD_CENTER; foto 3-actualizar 4
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
