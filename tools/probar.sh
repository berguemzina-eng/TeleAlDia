#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
adb install anterior.apk; adb install -r TeleAlDia.apk; sleep 15; adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 8
ir 3; foto 1-ajustes; toca corto "El tiempo"; adb shell input text Madrid; sleep 1; foto 2-escribir; t ENTER; foto 3-ciudades 5
t DPAD_CENTER; foto 4-elegida
ir 3; toca corto "Abrir mi pantalla"; foto 5-escritorio 6
toca largo "YouTube"; foto 6-menu; t DPAD_CENTER; sleep 1; toca largo "Play Store"; t DPAD_CENTER; foto 7-favoritas 2
toca largo "Play Music"; t DPAD_DOWN DPAD_DOWN DPAD_CENTER; foto 8-pin; t 8 9; foto 9-pin-a-medias 1; t 10 11; sleep 1; t 8 9 10 11; foto 10-protegida 2
toca corto "Play Music"; t 8 8 8 8; sleep 1; quien "PIN malo"; toca corto "Play Music"; t DPAD_CENTER 9 10 11; sleep 4; quien "PIN bueno (un 1 con el boton OK)"
ir 4; foto 11-diseno; toca corto "Enviar una foto"; foto 12-qr
read PU CL < <(python3 tools/toca.py url x); echo "puerto $PU"; adb forward tcp:9000 tcp:$PU
echo "pagina: $(curl -s -m 10 -o /tmp/p.html -w '%{http_code} %{size_download}' http://127.0.0.1:9000/$CL)  sin clave: $(curl -s -m 10 -o /dev/null -w '%{http_code}' http://127.0.0.1:9000/123)  no es foto: $(curl -s -m 10 -w '%{http_code}' --data-binary @tools/probar.sh http://127.0.0.1:9000/$CL)"
echo "foto: $(curl -s -m 20 -w ' %{http_code}' --data-binary @tools/foto.jpg http://127.0.0.1:9000/$CL)"; foto 13-con-foto 4
echo "cerrado despues: $(curl -s -m 5 -o /dev/null -w '%{http_code}' http://127.0.0.1:9000/$CL)"
ir 3; toca corto "Abrir mi pantalla"; foto 14-escritorio-foto 4
ir 3; toca corto "Salvapantallas"; sleep 2; quien "ajustes salvapantallas"; foto 15-ajustes-salva; t BACK
adb shell settings put secure screensaver_enabled 1; adb shell settings put secure screensaver_components $A/.Salvapantallas
adb shell service call dreams 1 >/dev/null; foto 16-salva 6; adb shell dumpsys dreams | grep -iE "mCurrentDreamName|currentDream" | head -2; foto 17-salva2 62; t DPAD_CENTER; sleep 2
ir 7; foto 18-acerca
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
