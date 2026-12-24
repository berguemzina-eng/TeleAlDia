#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
pin(){ t 8 9 10 11; sleep 2; }
adb install anterior.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 8
ir 3; toca corto "PIN para"; pin; pin; echo "PIN creado con la version anterior"
adb install -r TeleAlDia.apk; ir 3; foto 1-tras-actualizar; toca corto "Abrir mi pantalla"; foto 2-candados 5
toca corto "Ajustes"; foto 3-pide-pin 1; quien "Ajustes sin PIN"; t 8 8 8 8; sleep 1; quien "Ajustes con PIN malo"; toca corto "Ajustes"; pin; quien "Ajustes con PIN bueno"; t BACK
ir 3; toca corto "Abrir mi pantalla"; sleep 3; toca corto "Play Store"; quien "Play Store sin PIN"; pin; sleep 2; quien "Play Store con PIN"; adb shell am force-stop com.android.vending
ir 3; toca corto "Abrir mi pantalla"; sleep 3; toca largo "YouTube"; toca corto "Información"; foto 4-info-pide 1; quien "Informacion sin PIN"; t BACK
ir 5; toca corto "Abrir Ajustes"; foto 5-dentro-pide 1; quien "Atajo sin PIN"; pin; quien "Atajo con PIN"; t BACK; ir 5; toca corto "Abrir Ajustes"; quien "Segunda vez, sin repetir"; t BACK
ir 3; toca corto "Abrir mi pantalla"; sleep 3; ir 5; toca corto "Abrir Ajustes"; quien "Tras volver a Mi pantalla, cerrado otra vez"; t BACK
ir 3; toca corto "PIN para"; pin; foto 6-opciones 1; toca corto "No pedir"; foto 7-quitado 1; toca corto "Abrir mi pantalla"; sleep 3; toca corto "Ajustes"; quien "Ajustes abierto por eleccion"; t BACK
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
