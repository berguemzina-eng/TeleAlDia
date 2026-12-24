#!/bin/bash
A=es.telealdia.app; mkdir -p capturas; L=com.google.android.tvlauncher
adb(){ timeout 40 "$(which adb)" "$@" || { local e=$?; [ $e = 124 ] && echo "ADB COLGADO: $*"; return $e; }; }
foto(){ sleep "${2:-1.5}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.6; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
enlace(){ read P K < <(python3 tools/toca.py url); adb forward tcp:$P tcp:$P >/dev/null; U=http://127.0.0.1:$P/$K; echo "enlace $P ${#K} letras"; }
c(){ curl -s -m 15 -w ' [%{http_code}]' "$@"; echo; }
hora(){ adb shell cmd alarm set-timezone $1; sleep 2; adb shell date; }
pin(){ t 8 9 10 11; sleep 1.5; }
cp tools/f*.jpg .; ls -la vieja
LADO=DPAD_RIGHT
baja(){ for k in $(seq $1); do t DPAD_DOWN; done; }
busca(){ for v in 1 2 3 4 5; do R=$(python3 tools/toca.py corto "$1"); case "$R" in ok*) echo "$R"; sleep 1.5; return;; esac; [ $v = 1 ] && t $LADO $LADO; baja 3; done; echo "NO ENCONTRADO $1"; }
q(){ python3 -c "import sys,urllib.parse;print(urllib.parse.quote(sys.argv[1]))" "$1"; }
adb logcat -c; adb install TeleAlDia.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora America/Los_Angeles
ir 4; busca "Enviar fotos"; enlace; c --data-binary @f1.jpg "$U?n=$(q 'Atardecer')"; c --data-binary @f3.jpg "$U?n=$(q 'La abuela en el campo')"; c -X POST $U/fin; sleep 2; ir 4; busca "Ver el "; foto 1-album 1; sleep 6; t DPAD_CENTER; foto 2-pausa 1; t DPAD_RIGHT; foto 3-vertical 2; t DPAD_UP; foto 4-mayor 1; t DPAD_UP; foto 5-entera 1; t DPAD_DOWN DPAD_DOWN DPAD_DOWN; foto 6-menor 1; t DPAD_RIGHT; foto 7-otra-menor 4; t BACK; quien "al salir"
ir 3; toca corto "Abrir mi pantalla"; foto 8-home 4; hora America/Los_Angeles; adb shell cmd alarm set-time $(( ($(date +%s)+600)*1000 )); sleep 66; foto 9-home-otra 2
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
