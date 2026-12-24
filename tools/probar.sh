#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
adb(){ timeout 40 "$(which adb)" "$@" || { local e=$?; [ $e = 124 ] && echo "ADB COLGADO: $*"; return $e; }; }
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
L=com.google.android.tvlauncher; ver(){ adb shell dumpsys package $A | grep -m1 versionName; }
otra(){ adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; }
ciclo(){ otra; quien "$1: antes de apagar"; t POWER; sleep 4; t WAKEUP; sleep 5; quien "$1: al encender"; }
pin(){ t 8 9 10 11; sleep 2; }
otra(){ adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; }
adb install anterior.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10
adb install -r TeleAlDia.apk; sleep 2; ir 3; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 12
ir 3; toca corto "Salir siempre"; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; t HOME; sleep 2
# imita a la Xiaomi: su app se abre sola unos segundos despues de encender
canales(){ adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; }
canales; sleep 2; t POWER; sleep 5; t WAKEUP; sleep 2; canales; echo "canales abierta 1"; sleep 2; quien "A) 2 s despues"; sleep 3; canales; echo "canales otra vez"; sleep 2; quien "A) 2 s despues"; foto 1-tras-canales 0
t POWER; sleep 5; t WAKEUP; sleep 3; toca corto "YouTube"; sleep 6; quien "B) abro YouTube yo: se respeta"; sleep 12; quien "B) 18 s despues"
t HOME; sleep 2; toca corto "Ajustes"; sleep 3; quien "C) abro Ajustes yo"; t HOME; sleep 100
canales; sleep 4; quien "D) pasado el minuto y medio no molesta"
adb shell am kill $A; sleep 1; sleep 14; adb reboot; sleep 6; adb wait-for-device
for k in $(seq 1 26); do echo "  arranque +$((k*3)) s: boot=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') $(adb shell dumpsys activity activities 2>/dev/null | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; [ $k = 14 ] && canales; sleep 2; done
quien "E) tras arrancar con la de canales encima"; sleep 1; ir 3; toca corto "Registro"; foto 2-registro 2
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "WATCHDOG: $(adb logcat -d | grep -ciE "watchdog|not responding")"
echo "PROCESO: $(adb shell pidof $A)"
exit 0
