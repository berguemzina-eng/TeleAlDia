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
baja(){ for k in $(seq $1); do t DPAD_DOWN; done; }
busca(){ for v in 1 2 3 4 5; do R=$(python3 tools/toca.py corto "$1"); case "$R" in ok*) echo "$R"; sleep 1.5; return;; esac; baja 3; done; echo "NO ENCONTRADO $1"; }
q(){ python3 -c "import sys,urllib.parse;print(urllib.parse.quote(sys.argv[1]))" "$1"; }
adb install anterior.apk; adb logcat -c; adb logcat -G 8M; ir 4; busca "Enviar fotos"; enlace; c --data-binary @f1.jpg $U; c -X POST $U/fin; sleep 1
adb install -r TeleAlDia.apk; hora Europe/Madrid; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
echo "== fotos con nombre"; t DPAD_UP; ir 4; busca "Enviar fotos"; enlace; c --data-binary @f3.jpg "$U?n=$(q 'La abuela en el campo')"; c --data-binary @f2.jpg "$U?n=$(q 'أمي في وجدة')"; c -X POST $U/fin; sleep 2; ir 4; foto 1-diseno; baja 5; foto 2-diseno-abajo; busca "La abuela"; foto 3-menu-foto; t BACK
adb shell am start -n $A/.Album >/dev/null 2>&1; quien "album no exportado"; busca "Ver el "; foto 4-album 2; t DPAD_RIGHT; foto 5-album-retrato 2; t DPAD_CENTER; foto 6-album-pausa 1; t DPAD_RIGHT; foto 7-album-ar 2; t BACK; quien "al salir del album"
echo "== tiempo"; ir 3; toca corto "El tiempo"; adb shell input text Oujda; t ENTER; sleep 5; t DPAD_CENTER; sleep 1
echo "== mando"; ir 3; baja 4; busca "Mando desde"; enlace; UM=$U; t BACK; c -X POST $UM/inicio; sleep 3
c -X POST "$UM/enlace?g=1&n=$(q 'Canal de prueba')&u=$(q 'https://www.youtube.com/@YouTube')"; c -X POST "$UM/enlace?g=1&n=&u=example.com"; c -X POST "$UM/enlace?u=hola"; c "$UM/datos"
t HOME; adb shell am start -n $A/.MainActivity >/dev/null 2>&1; sleep 1; c -X POST $UM/inicio; foto 8-inicio-accesos 4
c -X POST "$UM/mensaje?t=$(q 'العشاء جاهز 😀 La cena está lista')"; foto 9-mensaje 2; quien "mensaje"; t DPAD_CENTER; sleep 1; quien "tras Vale"
c -X POST "$UM/enlace?u=example.com"; sleep 6; foto 10-web 0; quien "web"; t BACK; sleep 1; quien "tras la web"
c -X POST "$UM/enlace?u=$(q 'https://www.youtube.com/watch?v=jNQXAC9IVRw')"; sleep 4; quien "youtube"
echo "== mensaje y recordatorio sobre otra app"; M=$(adb shell date +%M | tr -d '\r'); H=$(adb shell date +%H | tr -d '\r'); N=$(( (10#$H*60+10#$M+1)%1440 )); c -X POST "$UM/recordatorio?h=$((N/60))&m=$((N%60))&d=1&t=$(q 'Empieza el partido')"; c -X POST "$UM/recordatorio?h=25&m=0&t=x"; for k in $(seq 14); do sleep 5; adb shell dumpsys activity activities | grep -m1 mResumedActivity | grep -q Aviso && break; done; adb shell date; quien "recordatorio"; foto 11-recordatorio 1; t DPAD_CENTER; sleep 1; quien "vuelve a la app"; c $UM/datos
echo "== recordatorio con la tele apagada"; N=$(( ($(adb shell date +%H | tr -d '\r' | sed 's/^0//')*60+$(adb shell date +%M | tr -d '\r' | sed 's/^0//')+1)%1440 )); c -X POST "$UM/recordatorio?h=$((N/60))&m=$((N%60))&d=0&t=$(q 'Llamar a casa')"; t POWER; sleep 75; t WAKEUP; adb shell date; sleep 5; quien "a los 5 s"; sleep 12; quien "a los 17 s"; foto 12-recordatorio-tarde 0; t DPAD_CENTER; c $UM/datos
echo "== apk"; ir 1; busca "Instalar un APK"; foto 13-qr-apk 1; enlace; c --data-binary @tools/toca.py $U; sleep 3; foto 14-apk-malo 0; ir 1; busca "Instalar un APK"; enlace; c --data-binary @$(ls vieja/*.apk | head -1) $U; sleep 5; foto 15-apk-bueno 0; busca "INSTALAR"; sleep 4; foto 16-android 0; t DPAD_DOWN; busca "Install"; sleep 8; foto 17-instalada 0; adb shell dumpsys package com.limelight | grep -m1 versionName
echo "== modo niños"; ir 3; baja 4; busca "Modo ni"; pin; pin; foto 18-ninos 1; toca corto "Elegir sus"; foto 19-elegir 1; t DPAD_CENTER; t DPAD_DOWN; t DPAD_CENTER; busca "GUARDAR"; ir 3; pin; baja 4; busca "Modo ni"; toca corto "Activarlo"; foto 20-modo-ninos 4; t BACK; quien "BACK en modo niños"; toca largo "Play"; foto 21-larga-ninos 1; c "$UM/apps"; c -X POST "$UM/enlace?u=example.com"; c -X POST "$UM/abrir?p=com.google.android.youtube.tv"; c -X POST "$UM/abrir?p=com.google.android.youtube.tv&pin=0000"
ir 0; foto 22-tele-ninos 1; t BACK; c -X POST $UM/inicio; sleep 1; toca corto "Salir del"; pin; foto 23-salida 3
echo "== letra grande y arabe"; ir 4; pin; busca "Tama"; sleep 1; ir 0; foto 24-inicio-grande; ir 3; foto 25-pantalla-grande; c -X POST $UM/inicio; foto 26-home-grande 4; ir 4; pin; toca corto "العربية"; sleep 2; ir 4; foto 27-diseno-ar; ir 3; baja 9; foto 28-pantalla-ar; c -X POST $UM/inicio; foto 29-home-ar-grande 4
echo "== fiestas"; n=30; ir 4; pin; busca "حجم"; for x in "معاينة رمضان" "معاينة عيد الفطر" "معاينة عيد الأضحى"; do t DPAD_UP; ir 4; busca "ألوان رمضان"; toca corto "$x"; sleep 1; busca "شفق"; sleep 1; c -X POST $UM/inicio; foto $n-fiesta 4; n=$((n+1)); ir 4; pin; done; foto 33-diseno-fiesta 1
echo "== Ramadan de verdad"; adb shell cmd alarm set-time $(( $(date -d '2027-02-20 11:00 UTC' +%s)*1000 )); adb shell date; c -X POST $UM/inicio; foto 34-ramadan 5; adb shell cmd alarm set-time $(( $(date +%s)*1000 ))
echo "== copia"; ir 3; pin; baja 6; busca "نسخة احت"; enlace; curl -s -o copia.zip $U/copia.zip; unzip -p copia.zip ajustes.json; echo; c --data-binary @copia.zip $U/recuperar; sleep 3; ir 4; baja 8; foto 35-tras-copia
adb shell settings put secure screensaver_components $A/.Salvapantallas; adb shell am start -n com.android.systemui/.Somnambulator >/dev/null; foto 36-salva 5; t BACK
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -40
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
