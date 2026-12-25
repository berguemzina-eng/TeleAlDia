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
adb logcat -G 8M; adb install anterior.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora Europe/Madrid; ab $A/.MainActivity
adb install -r TeleAlDia.apk; adb shell settings put global auto_time 0; adb shell pm disable-user --user 0 $L; ir 3; toca corto "Usarla como"; ir 5; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2
ir 3; busca "عند تشغيل"; busca "الظهور دائم"; ir 3; busca "من الهاتف"; toca corto "التحكم من"; foto 01-qr 1; enlace; UM=$U; t BACK
adb logcat -c; reloj "2026-12-27 17:58:00 +0100"
echo "== novedades"; t HOME; foto 02-novedades 6; t DPAD_CENTER; t DPAD_CENTER; sleep 1
c -X POST --data-urlencode "t=المفاتيح عند الجارة" $UM/nota; c -X POST --data-urlencode "t=طبيب سارة" -d "f=2026-12-28" -d "h=11:30" $UM/cita
echo "== ultimas"; for p in $YT com.android.vending com.google.android.play.games; do c -X POST "$UM/abrir?p=$p"; sleep 3; c -X POST $UM/inicio; sleep 2; done; foto 03-inicio 3; t DPAD_DOWN DPAD_DOWN; foto 04-foco 1; t DPAD_LEFT; foto 05-foco2 1; t DPAD_DOWN DPAD_DOWN DPAD_DOWN; foto 06-abajo 1
toca largo "YouTube"; foto 07-menu 1; t DPAD_DOWN; foto 08-menu-foco 1; t BACK; t DPAD_UP DPAD_UP DPAD_UP DPAD_UP; toca corto "المؤقت"; t DPAD_DOWN DPAD_DOWN; foto 09-cuenta 1; t BACK
echo "== foto vertical"; c -X POST --data-binary @f3.jpg $UM/foto; foto 10-vertical 3; t DPAD_CENTER DPAD_CENTER
echo "== ajustes"; ir 0; foto 11-tele 1; ir 3; foto 12-pantalla 1; busca "ما يظهر"; foto 13-seve 1; toca corto "الطقس"; foto 14-ciudad 1; t BACK BACK; ir 3; busca "العائلة"; foto 15-familia 1; toca corto "ساعات الهدوء"; t DPAD_DOWN; foto 16-silencio 1; t BACK; ir 5; foto 17-diseno 1; baja 12; foto 18-diseno2 1; ir 6; foto 19-acerca 1
echo "== fallo"; adb shell am crash $A; sleep 3; ir 6; baja 4; busca "عرض الأعطال"; foto 20-fallos 1; t BACK
echo "== ninos"; ir 3; busca "العائلة"; toca corto "وضع الأطفال"; foto 21-pin 1; pin; pin; foto 22-ninos 1; toca corto "اختيار"; toca corto "YouTube"; toca corto "Play Games"; foto 23-elegir 1; toca corto "حفظ"; toca corto "وضع الأطفال"; toca corto "الوقت في"; foto 24-tiempo 1; toca corto "30 دقيقة"; toca corto "وضع الأطفال"; foto 25-puesto 1; toca corto "تفعيل"; foto 26-inicio-ninos 4
toca corto "YouTube"; sleep 4; quien "jugando"; T=$(adb shell date +%s | tr -d '\r'); for k in $(seq 18); do T=$((T+80)); adb shell cmd alarm set-time ${T}000 >/dev/null 2>&1; sleep 1.5; done; foto 27-casi 0; quien "a los 24 min"; for k in $(seq 7); do T=$((T+80)); adb shell cmd alarm set-time ${T}000 >/dev/null 2>&1; sleep 1.5; done; foto 28-fin 2; quien "a los 33 min"; t HOME; sleep 3; quien "tras Inicio"; t BACK; quien "tras Atras"; ab com.android.tv.settings/.MainSettings; quien "otra app"; sleep 17; quien "15 s despues"
c -X POST "$UM/abrir?p=$YT"; t DPAD_CENTER; sleep 1; foto 29-pide-pin 0; pin; foto 30-mas 1; t DPAD_DOWN DPAD_CENTER; sleep 2; quien "con mas tiempo"; t HOME; foto 31-quedan 3
toca corto "الخروج"; pin; sleep 2; quien "fuera de ninos"; foto 32-normal 2
echo "== relojes"; adb shell settings put secure screensaver_components $A/.Salvapantallas; adb shell settings put secure screensaver_enabled 1; ir 5; pin; for r in "عقارب" "زليج" "كبيرة"; do ir 5; busca "$r"; adb shell am start -n com.android.systemui/.Somnambulator >/dev/null 2>&1; foto "33-reloj-$(echo "$r" | md5sum | cut -c1-3)" 6; t DPAD_CENTER; sleep 1; done
echo "== copia sola"; adb shell am force-stop $A; t HOME; sleep 95; ir 3; pin; busca "من الهاتف"; toca corto "نسخة"; foto 34-copias 1; t DPAD_DOWN; toca corto "العودة إلى"; foto 35-confirma 1; toca corto "استعادة"; foto 36-recuperada 4
echo "== poco sitio"; L=$(adb shell df -k /data | tail -1 | awk '{print $4}'); echo "libre $L KB"; adb shell fallocate -l $(( (L-420000)*1024 )) /data/local/tmp/lleno; t HOME; foto 37-poco 5; adb shell rm /data/local/tmp/lleno
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
