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
busca(){ for v in 1 2 3 4 5 6 7 8 9; do R=$(python3 tools/toca.py corto "$1"); case "$R" in ok*) echo "$R"; sleep 1.5; return;; esac; [ $v = 1 ] && t $LADO $LADO; baja 3; done; echo "NO ENCONTRADO $1"; }
q(){ python3 -c "import sys,urllib.parse;print(urllib.parse.quote(sys.argv[1]))" "$1"; }
adb logcat -c; adb logcat -G 8M; adb install anterior.apk; adb install -r TeleAlDia.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora America/Los_Angeles; D=$(adb shell date +%d | tr -d '\r'); MM=$(adb shell date +%m | tr -d '\r')
ir 3; baja 4; busca "Mando desde"; enlace; UM=$U; t BACK
adb shell ime enable $A/.Teclado; adb shell ime set $A/.Teclado; ir 3; busca "El tiempo"; sleep 1; toca corto "Nombre de la"; foto 1-es 1; t BACK BACK
ir 4; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2; ir 3; busca "الطقس"; sleep 1; toca corto "اسم المدينة"; foto 2-ar 1; c -X POST --data-urlencode 't=وجدة' $UM/escribir; c -X POST --data 'a=ok' $UM/escribir; sleep 6; foto 3-ciudades 0
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
