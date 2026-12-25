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
mide(){ # arranque en frio, mediana de 9, y memoria
 for q in "-a android.intent.action.MAIN -c android.intent.category.HOME -n $A/.BotonInicio" "-n $A/.MainActivity"; do for k in 1 2 3 4 5 6 7 8 9; do adb shell am force-stop $A; sleep 1.5; adb shell am start -W $q | grep TotalTime | tr -dc '0-9\n'; sleep 1.5; done | sort -n | tr '\n' ' ' | awk -v v="$1" -v q="$q" '{print "ARRANQUE " v " " (q ~ /Boton/ ? "Mi pantalla" : "Ajustes") " mediana " $5 " ms  (" $1 "-" $9 ")"}'; done
 adb shell am force-stop $A; sleep 1; adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $A/.BotonInicio >/dev/null; sleep 12; echo "MEMORIA $1: $(adb shell dumpsys meminfo $A | grep -m1 'TOTAL' )"; adb shell dumpsys gfxinfo $A | grep -E "Janky frames:|90th" | head -2; }
pkg(){ adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //'; }
reloj(){ adb shell cmd alarm set-time $(date -d "$1" +%s)000 2>&1 | grep -v '^$'; sleep 1; echo "hora tele $(adb shell date '+%F %H:%M:%S')"; }
YT=com.google.android.youtube.tv
ab(){ adb shell am start -n "$1" >/dev/null 2>&1; sleep 2; }
adb logcat -G 8M; adb install anterior.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora Europe/Madrid; ab $A/.MainActivity; adb shell pm disable-user --user 0 $L; ir 3; toca corto "Usarla como"
adb install -r TeleAlDia.apk; adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0; adb shell pm disable-user --user 0 $L; for v in 1 2 3 4; do ir 5; toca corto "العربية"; sleep 2; R=$(python3 tools/toca.py corto "حول التطبيق"); echo "arabe $R"; case "$R" in ok*) break;; esac; done; LADO=DPAD_LEFT; adb shell ping -c1 -W3 raw.githubusercontent.com | head -2; adb shell date
ir 3; busca "عند تشغيل"; busca "الظهور دائم"; ir 3; busca "من الهاتف"; toca corto "التحكم من"; foto 01-qr 1; enlace; UM=$U; t BACK
adb logcat -c; M=com.berguemzina.micamara
t HOME; sleep 4; t BACK; foto 02-sin-app 2; ir 3; busca "من الهاتف"; foto 03-fila 1; adb shell appops set $A REQUEST_INSTALL_PACKAGES allow; toca corto "الكاميرا"; sleep 12
for b in "Install" "INSTALL"; do R=$(python3 tools/toca.py corto "$b"); case "$R" in ok*) echo "$R"; break;; esac; done; sleep 12; foto 04-instalada 1; adb shell dumpsys package $M | grep -m1 versionName; ir 3; busca "من الهاتف"; foto 05-fila-despues 1
t HOME; foto 06-boton 4; toca corto "الكاميرا"; sleep 4; quien "abre"; t HOME; sleep 3; foto 07-vuelta 1; t DPAD_UP DPAD_UP DPAD_DOWN; t DPAD_CENTER; sleep 3; quien "con mando"
foto 08-foco 1; toca largo "الكاميرا"; foto 09-menu 1; toca corto "إخفاء"; foto 10-oculta 3
curl -s -m 5 -o /dev/null -w 'movimiento [%{http_code}]\n' -X POST --data-binary @foto.jpg "$UM/movimiento?n=x"
c "$UM/datos"
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
