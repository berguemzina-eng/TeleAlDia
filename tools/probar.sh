#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
adb install anterior.apk; adb install -r TeleAlDia.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 8
adb shell pm dump com.android.tv.settings | grep -iE "daydream|DREAM_SETTINGS" | sort -u | head -5
ir 3; toca corto "El tiempo"; adb shell input text Madrid; sleep 1; t ENTER; sleep 5; t DPAD_CENTER; sleep 2
toca corto "Abrir mi pantalla"; sleep 4
toca largo "Play Music"; toca corto "Pedir PIN"; foto 1-pin 1; t 8 9; foto 2-pin-a-medias 1; t 10 11; sleep 2; foto 3-repite 1; t 8 9 10 11; foto 4-protegida 2
toca corto "Play Music"; t 8 8 8 8; foto 5-malo 1; quien "PIN malo"
toca corto "Play Music"; t DPAD_CENTER DPAD_CENTER 9 10 11; sleep 4; quien "PIN bueno, el 1 con OK"; t BACK HOME; ir 3; toca corto "Abrir mi pantalla"; sleep 3
toca largo "Play Music"; foto 6-opciones-piden-pin 1; t 8 9 10 11; sleep 1; foto 7-menu-protegida 1; t BACK
ir 3; toca corto "PIN para"; t 8 9 10 11; sleep 1; foto 8-ajustar-pin 1; t BACK
ir 4; foto 9-diseno
ir 3; toca corto "Salvapantallas"; sleep 2; quien "ajustes salvapantallas"; foto 10-lista-salva; t BACK BACK
adb root; sleep 3; adb wait-for-device
adb shell settings put secure screensaver_enabled 1; adb shell settings put secure screensaver_components $A/.Salvapantallas
adb shell service call dreams 1; foto 11-salva 7; adb shell dumpsys dreams | grep -iE "Name=" | head -2; foto 12-salva2 58; foto 13-salva3 60; t DPAD_CENTER; sleep 2; quien "al despertar"
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
