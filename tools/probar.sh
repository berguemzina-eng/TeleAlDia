#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
L=com.google.android.tvlauncher; ver(){ adb shell dumpsys package $A | grep -m1 versionName; }
otra(){ adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; }
ciclo(){ otra; quien "$1: antes de apagar"; t POWER; sleep 4; t WAKEUP; sleep 5; quien "$1: al encender"; }
adb install anterior.apk; adb install -r TeleAlDia.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10
ir 3; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 12; t HOME; sleep 3; quien "inicio"; foto 1-antes 1
toca largo "Televisión"; foto 2-ocultar 1; toca corto "Ocultar"; foto 3-sin-tele 2
ciclo "SIN activar"
ir 3; foto 4-fila; toca corto "Salir siempre"; sleep 2; quien "permiso"; foto 5-permiso; toca corto "Tele al D"; foto 6-permiso2; t BACK BACK; ir 3; foto 7-estado
adb shell appops get $A SYSTEM_ALERT_WINDOW; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; ir 1; ir 3; foto 8-permitido
ciclo "ACTIVADO"
ciclo "ACTIVADO, otra vez"
adb shell am start -n $A/.MainActivity --ei seccion 1 >/dev/null; sleep 2; t POWER; sleep 3; t WAKEUP; sleep 4; quien "desde Tele al Dia"
sleep 20; adb reboot; sleep 10; adb wait-for-device; for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
sleep 25; quien "tras reiniciar"; foto 9-reinicio 1
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
