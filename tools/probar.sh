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
ir 3; toca corto "PIN para"; pin; pin; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 12
adb install -r TeleAlDia.apk; sleep 2; t HOME; sleep 3
ciclo(){ otra; echo "$1 abierta"; t POWER; sleep 4; t WAKEUP; sleep 5; quien "$1: al encender"; }
toca corto "Tele al D"; pin; ir 3; toca corto "Salir siempre"; quien "permiso"; echo "mismo orden que se colgo"
adb shell appops set $A SYSTEM_ALERT_WINDOW allow; echo "permiso dado"; t HOME; echo "inicio pulsado"; sleep 2; quien "inicio"
for k in 1 2 3 4 5; do ciclo "vuelta $k"; done
toca corto "Tele al D"; pin; t POWER; sleep 4; t WAKEUP; sleep 5; quien "apagada dentro de Tele al Dia"
toca corto "Tele al D"; sleep 1; t POWER; sleep 4; t WAKEUP; sleep 5; quien "apagada con el PIN a la vista"; foto 1-final 1
adb shell am start -n $A/.MainActivity >/dev/null; sleep 2; quien "sigue pidiendo PIN"; foto 2-pin 1; t BACK
ps -A >/dev/null; echo "CPU: $(adb shell top -b -n 1 -m 5 | tail -5 | tr '\n' '|')"
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "WATCHDOG: $(adb logcat -d | grep -ciE "watchdog|not responding")"
echo "PROCESO: $(adb shell pidof $A)"
exit 0
