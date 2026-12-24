#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
adb install anterior.apk; adb install -r TeleAlDia.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 8
ir 3; toca corto "El tiempo"; adb shell input text Madrid; sleep 1; t ENTER; sleep 5; t DPAD_CENTER; sleep 2
toca corto "Abrir mi pantalla"; sleep 5; toca largo "Play Music"; toca corto "Pedir PIN"; foto 1-pin 1; t BACK
ir 4; toca corto "Enviar una foto"; read PU CL < <(python3 tools/toca.py url x); adb forward tcp:9000 tcp:$PU
echo "foto: $(curl -s -m 20 -w ' %{http_code}' --data-binary @tools/foto.jpg http://127.0.0.1:9000/$CL)"; sleep 3
ir 3; toca corto "Salvapantallas"; sleep 2; adb shell input tap 1333 229; foto 2-lista 2; toca corto "Reloj de Tele"; foto 3-elegido 2
toca corto "Start now"; foto 4-salva 5; adb shell dumpsys dreams | grep -iE "Name=" | head -2; foto 5-salva2 58; foto 6-salva3 59; t DPAD_CENTER; sleep 3; quien "al despertar"; adb shell dumpsys dreams | grep -iE "Name=" | head -1
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
