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
mkdir -p o; javac -d o app/src/main/java/es/telealdia/app/Adb.java tools/es/telealdia/app/AdbReal.java; adb kill-server; sleep 2; timeout 150 java -cp o es.telealdia.app.AdbReal 2>&1 | cut -c1-300 | head -12; adb start-server; sleep 3; timeout 60 adb wait-for-device; adb logcat -G 8M; adb install anterior.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora Europe/Madrid; ab $A/.MainActivity; adb shell pm disable-user --user 0 $L; ir 3; toca corto "Usarla como"
adb install -r TeleAlDia.apk; adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0; adb shell pm disable-user --user 0 $L; for v in 1 2 3 4; do ir 5; toca corto "العربية"; sleep 2; R=$(python3 tools/toca.py corto "حول التطبيق"); echo "arabe $R"; case "$R" in ok*) break;; esac; done; LADO=DPAD_LEFT; adb shell ping -c1 -W3 raw.githubusercontent.com | head -2; adb shell date
ir 3; busca "عند تشغيل"; busca "الظهور دائم"; ir 3; busca "من الهاتف"; toca corto "التحكم من"; foto 01-qr 1; enlace; UM=$U; t BACK
adb logcat -c; M=com.berguemzina.micamara; W=https://raw.githubusercontent.com/berguemzina-eng/MiCamara-App/main
F=$(curl -s $W/version.json | python3 -c "import json,sys;print(json.load(sys.stdin)['archivo'])"); curl -sLo cam.apk $W/$F; adb install cam.apk
ab com.google.android.youtube.tv/com.google.android.apps.youtube.tv.activity.ShellActivity; sleep 8; t HOME; adb shell am start -a android.intent.action.MAIN -n $M/.PrincipalActivity >/dev/null; sleep 3; t HOME
X=$(python3 tools/puente.py mira 5555); echo "adbd del emulador: $X"; case "$X" in real*) adb reverse tcp:5555 tcp:5555;; *) (python3 tools/puente.py sirve > puente.txt 2>&1 &); sleep 1; adb reverse tcp:5555 tcp:5600;; esac; adb reverse --list; echo "adb: $(adb shell getprop ro.adb.secure) puerto $(adb shell getprop service.adb.tcp.port) $(adb shell netstat -ltn 2>/dev/null | grep -c 5555)"
ir 2; foto 02-sin-activar 4; busca "Mi Cámara"; foto 03-opciones-sin 0; toca corto "حذف التطبيق"; sleep 2; foto 04-pregunta-android 0; quien "pregunta"; t BACK; sleep 3
ir 2; sleep 3; toca corto "تفعيل"; sleep 4; foto 05-permitir 0; quien "permitir"; python3 tools/toca.py corto "Always allow"; foto 06-siempre 1; for b in 'OK"' 'ALLOW"' 'Allow"'; do R=$(python3 tools/toca.py corto "$b"); case "$R" in ok*) echo "$R"; break;; esac; done; sleep 6; adb logcat -d | grep -E "adb client authorized|Error writing key|Consola, intento" | cut -c1-160
# Aceptada, el emulador ni guarda la clave ni mantiene dos conexiones: las órdenes siguen por el puente.
for v in 1 2 3; do t BACK; done; (python3 tools/puente.py sirve > puente.txt 2>&1 &); sleep 1; adb reverse --remove-all; adb reverse tcp:5555 tcp:5600
listo(){ python3 tools/toca.py corto "حذف عدة" | grep -q "^ok"; }
for v in 1 2 3; do ir 0; ir 2; sleep 12; if listo; then t BACK; break; fi; toca corto "تفعيل"; sleep 25; if listo; then t BACK; break; fi; done; ir 0; ir 2; sleep 20; cat puente.txt
foto 07-lista 0
esta(){ echo "$1: instalada $(adb shell pm list packages --user 0 | grep -c "$2")  en /data $(adb shell pm path $2 2>/dev/null | grep -c /data/)"; }
PJ=com.google.android.play.games
echo "=== actualizada: se reinstala encima para que tenga copia en /data"; P=$(adb shell pm path $PJ | head -1 | sed 's/package://' | tr -d '\r'); echo "$P"; adb pull "$P" pj.apk | tail -1; adb install -r pj.apk; esta antes $PJ; ir 0; ir 2; sleep 20
echo "=== borrar YouTube, una sola"; esta antes $YT; busca "YouTube"; foto 08-opciones 0; toca corto "حذفه من"; foto 09-seguro 1; toca corto 'حذف"'; sleep 24; foto 10-borrada 0; esta despues $YT; t HOME; foto 11-inicio 4
echo "=== borrar varias: Play Games actualizada, Mi Camara"; ir 0; ir 2; sleep 20; toca corto "حذف عدة"; foto 12-varias 1; toca corto "Google Play Games"; toca corto "Mi Cámara"; foto 13-marcadas 1; toca corto "متابعة"; foto 14-seguro 1; toca corto 'حذف"'; sleep 32; foto 15-hecho 0; esta despues $PJ; esta despues $M; adb shell pm list packages -u --user 0 | grep -E "$PJ|$YT"
echo "=== recuperar"; busca "استرجاع"; foto 16-recuperar 1; toca corto "YouTube"; sleep 24; foto 17-recuperada 0; esta recuperada $YT; adb shell pm list packages -d | grep -c youtube; ab com.google.android.youtube.tv/com.google.android.apps.youtube.tv.activity.ShellActivity; quien "abre"; sleep 3; t HOME; foto 18-inicio 4
echo "=== reinicio: lo borrado sigue borrado"; esta "antes de reiniciar" $PJ; adb shell dumpsys package $PJ | grep -m2 -E "User 0:|codePath"
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
echo "PUENTE:"; cat puente.txt; adb logcat -d | grep "Sin limpieza"
timeout 20 adb reboot; sleep 20; for v in 1 2 3 4 5 6 7 8 9; do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 10; done; sleep 15
esta "tras reiniciar" $PJ; esta "tras reiniciar" $YT; adb shell dumpsys package $PJ | grep -m1 "User 0:"; foto 19-reinicio 2
exit 0
