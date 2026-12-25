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
echo "== foto al momento"; c -X POST --data-binary @f1.jpg $UM/foto; foto 2-vistazo 3; c -X POST --data-binary @f3.jpg $UM/foto; foto 3-vistazo-otra 3; quien "foto"; echo "restos: $(adb shell run-as $A ls cache 2>&1 | head -3)"; t DPAD_CENTER; sleep 1; quien "tras OK"; c -X POST --data-binary @tools/toca.py $UM/foto
echo "== visperas 19:00"; reloj "2026-12-27 18:59:50 +0100"; foto 4-vispera 14; t DPAD_CENTER; sleep 1; quien "tras vale"
echo "== apertura a su hora, con otra app delante"; c -X POST "$UM/apertura?p=$YT&h=20&m=0&d=1"; c -X POST "$UM/apertura?p=no.existe&h=20&m=0&d=1"; adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 2; reloj "2026-12-27 19:59:52 +0100"; foto 5-cuenta 11; quien "contando"; sleep 14; quien "abierta"; foto 6-abierta 1
echo "== se para con OK"; c -X POST "$UM/apertura?p=$YT&h=20&m=30&d=0"; c -X POST $UM/inicio; sleep 3; reloj "2026-12-27 20:29:54 +0100"; sleep 9; quien "contando"; t DPAD_CENTER; sleep 14; quien "parada"; c $UM/datos | grep -o '"aperturas":[^]]*'
echo "== una hora antes y aviso con apertura a la vez"; c -X POST "$UM/apertura?p=$YT&h=10&m=30&d=0"; reloj "2026-12-28 08:59:54 +0100"; foto 7-manana 10; t DPAD_CENTER; sleep 1; reloj "2026-12-28 10:29:54 +0100"; foto 8-aviso-y-app 12; sleep 12; foto 9-sigue-aviso 0; t DPAD_CENTER; foto 10-cuenta-detras 1; sleep 14; quien "abierta al final"
echo "== ajustes"; ir 3; busca "العائلة"; foto 11-familia 1; toca corto "مواعيد"; foto 12-citas 1; t BACK; toca corto "ملاحظة"; foto 13-nota 1; t BACK BACK
ir 3; busca "عند تشغيل"; foto 14-encender 1; toca corto "فتح التطبيقات في"; foto 15-aperturas 1; t DPAD_CENTER; foto 16-elige 1; t DPAD_CENTER; foto 17-hora 1; t DPAD_DOWN DPAD_CENTER; foto 18-minuto 1; t DPAD_DOWN DPAD_CENTER; foto 19-cuando 1; t DPAD_CENTER; foto 20-hecho 1; c $UM/datos | grep -o '"aperturas":[^]]*'
toca corto "فتح تطبيق عند"; foto 21-al-encender 1; toca corto "YouTube"; foto 22-elegida 1
echo "== copia"; ir 3; busca "من الهاتف"; toca corto "نسخة"; foto 23-copia 1; t BACK
echo "== encender: la app elegida se abre sola"; c -X POST $UM/inicio; sleep 3; adb shell am force-stop com.google.android.youtube.tv; timeout 40 "$(which adb)" reboot; timeout 200 "$(which adb)" wait-for-device; for k in $(seq 60); do [ "$(timeout 10 "$(which adb)" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done; for k in 1 2 3 4 5 6 7 8 9 10; do quien "+$((k*4))"; [ $k = 4 ] && foto 24-encendida 0; sleep 3; done; foto 25-tras-encender 1
adb logcat -d | grep -oE "FATAL.*" | head
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
