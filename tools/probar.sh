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
adb logcat -G 8M; adb install anterior.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora Europe/Madrid; adb shell cmd alarm set-timezone America/Los_Angeles
adb install -r TeleAlDia.apk; adb shell pm disable-user --user 0 $L; ir 3; toca corto "Usarla como"; ir 5; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2
ir 4; busca "إرسال صور"; enlace; c --data-binary @f1.jpg "$U?n=$(q 'غروب')"; c --data-binary @f3.jpg "$U?n=$(q 'الجدة في البادية')"; c --data-binary @f2.jpg "$U?n=$(q 'الجبل')"; c -X POST $U/fin; sleep 2
adb logcat -c
echo "== pantallas para la guia"; ir 3; foto 1-shashati; n=1; for g in "ما يظهر" "من الهاتف" "العائلة" "عند تشغيل"; do ir 3; busca "$g"; foto 2$n-grupo 1; n=$((n+1)); done; ir 4; foto 3-album 2; ir 5; foto 4-diseno 2; baja 8; foto 5-diseno-abajo 1
ir 3; busca "من الهاتف"; toca corto "التحكم من"; foto 6-mando 1; enlace; UM=$U; t BACK; sleep 1; foto 7-sigue-en-grupo 1; quien "x"; t BACK; sleep 1; foto 8-atras 1; t BACK; sleep 1; foto 9-atras2 1
c -X POST "$UM/enlace?g=1&n=$(q 'قناة الأطفال')&u=youtube.com/@x"; c -X POST --data 'r=Dar&p=12345678' $UM/invitados; c -X POST "$UM/cuenta?q=cocina&m=9"; ir 3; busca "ما يظهر"; toca corto "الطقس"; toca corto "اسم المدينة"; adb shell ime enable $A/.Teclado; adb shell ime set $A/.Teclado; sleep 1; t DPAD_CENTER; toca corto "اسم المدينة"; sleep 1; c -X POST --data-urlencode 't=وجدة' $UM/escribir; foto 10-teclado 1; c -X POST --data 'a=ok' $UM/escribir; sleep 6; t DPAD_CENTER DPAD_CENTER; sleep 2; foto 11-vuelve-fila 1
c -X POST $UM/inicio; sleep 5; toca largo "YouTube"; foto 12-menu-app 1; t DPAD_CENTER; sleep 2; foto 13-home 2; adb shell am force-stop $A; adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; sleep 1; foto 13b-recien 0; sleep 3; foto 13c-luego 0; toca corto "ألبوم"; sleep 1; foto 14-album 6; t BACK; toca corto "واي فاي"; foto 15-wifi 1; t BACK; c -X POST "$UM/mensaje?t=$(q 'العشاء جاهز')"; foto 16-mensaje 1; t BACK
echo "== memoria baja"; adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 2; adb shell am send-trim-memory $A MODERATE; sleep 1; echo "detras: $(adb shell dumpsys meminfo $A | grep -m1 TOTAL)"; c -X POST $UM/inicio; foto 17-tras-trim 3
adb shell am start -n $A/.MainActivity --ei seccion 6 >/dev/null 2>&1; foto 18-acerca 2; ir 7; foto 19-fuentes 1; t BACK; sleep 1; foto 20-acerca-otra 1
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
