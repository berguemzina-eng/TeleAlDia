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
adb logcat -G 8M; adb install anterior.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora Europe/Madrid
adb install -r TeleAlDia.apk; adb shell settings put global auto_time 0; adb shell pm disable-user --user 0 $L; ir 3; toca corto "Usarla como"; ir 5; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2
ir 3; busca "عند تشغيل"; busca "الظهور دائم"; ir 3; busca "من الهاتف"; toca corto "التحكم من"; enlace; UM=$U; t BACK
adb logcat -c
echo "== datos desde el movil"; reloj "2026-12-27 17:58:00 +0100"
c -X POST --data-urlencode "t=المفاتيح عند الجارة" $UM/nota
c -X POST --data-urlencode "t=طبيب سارة" -d "f=2026-12-28" -d "h=11:30" $UM/cita; c -X POST --data-urlencode "t=سفر إلى وجدة" -d "f=2027-01-02" $UM/cita; c -X POST --data-urlencode "t=قديم" -d "f=2026-12-01" $UM/cita; c -X POST --data-urlencode "t=mal" -d "f=2026-13-41" $UM/cita
c -X POST $UM/inicio; foto 1-home-nota 5; c $UM/datos | cut -c1-600
c -X POST "$UM/apertura?p=$YT&h=20&m=0&d=1"
echo "== copia y recuperar"; ir 3; busca "من الهاتف"; toca corto "نسخة"; enlace; curl -s -m 15 $U/copia.zip -o copia.zip; ls -la copia.zip; c -X POST --data 't=' $UM/nota; c -X POST "$UM/quitar?cita=0"; c -X POST "$UM/quitar?apertura=0"; c $UM/datos | cut -c1-200; c -X POST --data-binary @copia.zip $U/recuperar; sleep 4; c $UM/datos | cut -c1-420
echo "== con PIN no se abre sola"; t BACK; c -X POST $UM/inicio; sleep 3; toca largo "YouTube"; toca corto "طلب"; foto 1-pin 1; pin; pin; foto 2-protegida 2; c -X POST "$UM/apertura?p=$YT&h=21&m=0&d=1"; adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 2; reloj "2026-12-27 19:59:54 +0100"; foto 3-pide-pin 7; quien "a las 20"; sleep 14; quien "despues"
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
