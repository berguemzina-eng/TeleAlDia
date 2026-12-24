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
pin(){ t 8 9 10 11; sleep 2; }
otra(){ adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; }
adb install anterior.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10
ir 3; toca corto "PIN para"; pin; pin; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 12
adb install -r TeleAlDia.apk; sleep 2; t HOME; sleep 3; foto 1-candados
toca corto "Tele al D"; foto 2-pide 1; quien "sin PIN"; t 8 8 8 8; sleep 1; quien "PIN malo"; toca corto "Tele al D"; pin; quien "PIN bueno"; foto 3-dentro 1
toca corto "Android"; toca corto "Abrir Ajustes"; quien "Ajustes desde dentro, sin repetir"; t BACK; sleep 1; quien "de vuelta"; foto 4-de-vuelta 1
t HOME; sleep 2; ir 1; foto 5-por-otra-via 1; quien "abierta por otra via"; echo "se ve algo sin PIN: $(adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -c 'Buscar actualizaciones')"; t BACK; sleep 2; quien "cancelar cierra"
t HOME; sleep 1; toca corto "Tele al D"; pin; ir 3; foto 6-mipantalla; toca corto "PIN para"; pin; foto 7-menu-pin 1; toca corto "No pedir PIN en Tele"; foto 8-quitado 1; t HOME; sleep 2; toca corto "Tele al D"; quien "abierta por eleccion"
ir 3; toca corto "Salir siempre"; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; t HOME; sleep 2
otra; t POWER; sleep 4; t WAKEUP; sleep 5; quien "al encender"
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
