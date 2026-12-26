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
adb logcat -c; M=com.berguemzina.micamara; W=https://raw.githubusercontent.com/berguemzina-eng/MiCamara-App/main
F=$(curl -s $W/version.json | python3 -c "import json,sys;print(json.load(sys.stdin)['archivo'])"); curl -sLo cam.apk $W/$F; adb install cam.apk
ab com.google.android.youtube.tv/com.google.android.apps.youtube.tv.activity.ShellActivity; sleep 8; t HOME; adb shell am start -a android.intent.action.MAIN -n $M/.PrincipalActivity >/dev/null; sleep 3; t HOME
X=$(python3 tools/puente.py mira 5555); echo "adbd del emulador: $X"; case "$X" in real*) adb reverse tcp:5555 tcp:5555;; *) (python3 tools/puente.py sirve > puente.txt 2>&1 &); sleep 1; adb reverse tcp:5555 tcp:5600;; esac; adb reverse --list; echo "adb: $(adb shell getprop ro.adb.secure) puerto $(adb shell getprop service.adb.tcp.port) $(adb shell netstat -ltn 2>/dev/null | grep -c 5555)"
ir 2; foto 02-sin-activar 4; busca "Mi Cámara"; foto 03-opciones-sin 0; toca corto "حذف التطبيق"; sleep 2; foto 04-pregunta-android 0; quien "pregunta"; t BACK; sleep 3
ir 2; sleep 3; toca corto "تفعيل"; sleep 4; foto 05-permitir 0; quien "permitir"; python3 tools/toca.py corto "Always allow"; foto 06-siempre 1; for b in 'OK"' 'ALLOW"' 'Allow"'; do R=$(python3 tools/toca.py corto "$b"); case "$R" in ok*) echo "$R"; break;; esac; done; sleep 6; adb logcat -d | grep -E "adb client authorized|Error writing key|Consola, intento" | cut -c1-160
# El emulador no puede guardar la clave aceptada: se la guarda la prueba, tal como la mostró la tele.
adb logcat -d | grep -m1 "Received public key:" | sed 's/.*Received public key: //' | tr -d '\r' > clave; wc -c clave; for v in 1 2 3; do t BACK; done; sleep 2
adb root; sleep 5; timeout 60 adb wait-for-device; adb push clave /data/local/tmp/clave; adb shell "cat /data/local/tmp/clave >> /data/misc/adb/adb_keys; chown system:shell /data/misc/adb/adb_keys; chmod 640 /data/misc/adb/adb_keys; restorecon /data/misc/adb/adb_keys; ls -la /data/misc/adb"; adb reverse tcp:5555 tcp:5555; adb logcat -c
ir 0; ir 2; sleep 25; listo(){ python3 tools/toca.py corto "سرعة" | grep -q "^ok"; }
if listo; then echo "ENLACE: con el adbd de verdad"; t BACK; ir 2; sleep 15; else adb logcat -d | grep -E "adbd|TeleAlDia" | tail -25 | cut -c1-200; (python3 tools/puente.py sirve > puente.txt 2>&1 &); sleep 1; adb reverse --remove-all; adb reverse tcp:5555 tcp:5600; ir 0; ir 2; sleep 6; toca corto "تفعيل"; sleep 30; if listo; then echo "ENLACE: por el puente"; toca corto "سرعة"; else echo "NO SE ACTIVA"; cat puente.txt; adb logcat -d | grep -E "TeleAlDia" | tail; foto 07-lista 0; exit 0; fi; fi
foto 07-lista 0; adb shell dumpsys package $A | grep -A1 "WRITE_SECURE_SETTINGS: granted"; adb shell appops get $A GET_USAGE_STATS
baja 7; foto 08-lista-abajo 1; ir 0; ir 2; sleep 20; foto 09-otra-vez 0; toca corto "ترتيب"; foto 10-memoria 1; toca corto "ترتيب"; foto 11-sin-abrir 1; toca corto "ترتيب"
toca corto "مسح المؤقتة"; foto 12-borrando 0; sleep 22; foto 13-temporales 0; toca corto "إغلاق ما"; sleep 24; foto 14-fondo 0; toca corto "سرعة"; adb shell settings get global window_animation_scale; foto 15-anim 0; toca corto "سرعة"; adb shell settings get global animator_duration_scale
busca "YouTube"; foto 16-opciones 0; toca corto "تعطيله"; foto 17-seguro 1; toca corto 'تعطيل"'; sleep 22; adb shell pm list packages -d | grep youtube; foto 18-apagada 0; busca "YouTube"; foto 19-apagada-op 0; toca corto "إعادة"; sleep 22; echo "apagadas: $(adb shell pm list packages -d | grep -c youtube)"
ir 0; ir 2; sleep 20; toca corto "حذف عدة"; foto 20-varias 1; toca corto "Mi Cámara"; foto 21-marcada 1; toca corto "متابعة"; foto 22-seguro 1; toca corto 'حذف"'; sleep 25; echo "camara: $(adb shell pm list packages | grep -c $M)"; foto 23-borrada 0
ir 3; busca "ما يظهر على"; foto 24-grupo 1; toca corto "اختيار"; foto 25-ver 1; toca corto "YouTube"; toca corto "Play Store"; foto 26-quitadas 1; toca corto "تم"; t HOME; sleep 4; foto 27-inicio 0; t BACK; sleep 1; foto 27-inicio 0; ir 3; busca "ما يظهر على"; toca corto "اختيار"; toca corto "YouTube"; foto 28-vuelve 1; toca corto "تم"; t HOME; foto 29-inicio2 4
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
echo "PUENTE:"; cat puente.txt; adb logcat -d | grep "Sin limpieza"; echo "APAGAR SOLA:"; adb shell settings put global telealdia_apagar 1
cat > ap.sh <<'E'
R=/sdcard/ap.txt; sleep 4; echo "antes $(settings get global adb_enabled)" > $R
am start -n es.telealdia.app/.MainActivity --ei seccion 2; sleep 25; echo "limpiando $(settings get global adb_enabled)" >> $R
am start -n es.telealdia.app/.MainActivity --ei seccion 0; sleep 5; echo "al salir $(settings get global adb_enabled)" >> $R
am start -n es.telealdia.app/.MainActivity --ei seccion 2; sleep 28; echo "otra vez $(settings get global adb_enabled)" >> $R; uiautomator dump /sdcard/fin.xml; screencap -p /sdcard/fin.png
am start -n es.telealdia.app/.MainActivity --ei seccion 0; sleep 5; echo "al salir $(settings get global adb_enabled)" >> $R
settings put global telealdia_apagar 0; settings put global adb_enabled 1; echo fin >> $R
E
adb push ap.sh /data/local/tmp/; adb shell "setsid sh /data/local/tmp/ap.sh >/dev/null 2>&1 &"; sleep 85; timeout 60 adb wait-for-device; sleep 3; adb shell cat /sdcard/ap.txt; adb pull /sdcard/fin.png capturas/30-sola.png
exit 0
