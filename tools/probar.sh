#!/bin/bash
A=es.telealdia.app; L=com.google.android.tvlauncher; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.8; done; }
ver(){ adb shell dumpsys package $A | grep -m1 versionName; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
adb install TeleAlDia.apk; sleep 15; adb logcat -c; echo "ANTES: $(ver)"
adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null 2>&1; adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10
adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; sleep 2; t DPAD_DOWN DPAD_CENTER; sleep 2
adb shell pm disable-user --user 0 $L; sleep 12; t HOME; sleep 3; quien "inicio"; foto 1-aviso
t DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_LEFT DPAD_CENTER; foto 2-lista 3
t DPAD_DOWN DPAD_CENTER; foto 3-confirmar 12; t DPAD_RIGHT DPAD_CENTER; foto 4-justo-despues 12
echo "DESPUES: $(ver)"; quien "sin tocar nada"
t HOME; sleep 3; quien "boton Inicio"; foto 5-inicio
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
exit 0
