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
adb logcat -c; adb logcat -G 8M; adb install anterior.apk; adb install -r TeleAlDia.apk; adb shell appops set $A SYSTEM_ALERT_WINDOW allow; hora America/Los_Angeles; D=$(adb shell date +%d | tr -d '\r'); MM=$(adb shell date +%m | tr -d '\r')
ir 3; baja 4; busca "Mando desde"; enlace; UM=$U; t BACK
c -X POST --data-binary @f3.jpg "$UM/cumple?n=$(q 'Sara')&d=$((10#$D))&m=$((10#$MM))"; c -X POST "$UM/cumple?n=$(q 'سيدي أحمد')&d=$((10#$D))&m=$((10#$MM))"; c -X POST "$UM/cumple?n=Mal&d=31&m=2"; c -X POST "$UM/cumple?n=Otro&d=1&m=6"
c -X POST --data 'r=Casa Wifi&p=clave;de:prueba' $UM/invitados; c -X POST --data 'r=Casa&p=corta' $UM/invitados
c -X POST $UM/inicio; sleep 7; quien "cumple"; foto 1-cumple 0; sleep 14; foto 2-cumple2 0; t DPAD_CENTER; sleep 1; quien "tras cumple"; foto 3-home 1; c $UM/datos
toca corto "Wifi para"; foto 4-wifi 1; t BACK; toca corto "Temporizador"; foto 5-cocina 1; t BACK
c -X POST "$UM/cuenta?q=cocina&m=1"; sleep 2; foto 6-contando 0; sleep 58; quien "cocina"; foto 7-cocina-fin 0; t DPAD_CENTER DPAD_CENTER; sleep 1; quien "tras cocina"
echo "== fotos, videos y musica"; ir 4; busca "Enviar fotos y"; enlace; c --data-binary @f1.jpg "$U?n=Atardecer"; c --data-binary @tools/v1.mp4 "$U?v=1&n=$(q 'La playa')"; c --data-binary @tools/v2.mp4 "$U?v=1&n=Vertical"; c --data-binary @tools/toca.py "$U?v=1"; c -X POST $U/fin; sleep 3; ir 4; for v in 1 2 3 4; do baja 4; done; foto 8-diseno; busca "Música del"; toca corto "Enviar canciones"; foto 9-qr-musica 1; enlace; c --data-binary @tools/cancion.mp3 "$U?n=$(q 'Canción de prueba')"; c --data-binary @f1.jpg "$U?n=no"; c -X POST $U/fin; sleep 2
adb logcat -c; ir 4; busca "Ver el "; sleep 2; foto 10-album 0; adb shell dumpsys media.audio_flinger | grep -cE "^ +[0-9]+ +(yes|A)" ; adb shell dumpsys audio | grep -E "player piid.*started" | tail -2; sleep 7; foto 11-video 0; sleep 1; foto 12-video-despues 0; adb shell dumpsys audio | grep -E "player piid.*started" | tail -2; sleep 5; foto 13-video-vertical 0; t DPAD_CENTER; sleep 1; foto 14-video-pausa 0; t DPAD_UP DPAD_UP; foto 15-video-entero 1; t DPAD_CENTER; sleep 6; foto 16-siguiente 0; t BACK; sleep 1; adb shell dumpsys audio | grep -cE "player piid.*telealdia.*started|player piid.*started"; quien "al salir"
echo "== iconos y orden"; ir 4; busca "Tamaño de los i"; ir 3; busca "Orden de"; toca corto "4  ·"; foto 17-orden 1; toca corto "3  ·"; toca corto "Listo"; toca corto "LISTO"; ir 3; c -X POST $UM/inicio; foto 18-iconos-grandes 5; ir 4; busca "Tamaño de los i"; c -X POST $UM/inicio; foto 19-iconos-chicos 5
echo "== teclado"; ir 3; busca "Escribir desde"; foto 20-teclado-pasos 1; t BACK; adb shell ime enable $A/.Teclado; adb shell ime set $A/.Teclado; sleep 1; c -X POST --data 't=nada' $UM/escribir; ir 3; busca "El tiempo"; sleep 2; foto 21-teclado 0; c -X POST --data-urlencode 't=Ouj' $UM/escribir; t DPAD_RIGHT DPAD_RIGHT DPAD_DOWN DPAD_CENTER; foto 22-teclado-mando 1; t DPAD_LEFT DPAD_LEFT DPAD_CENTER DPAD_CENTER; c -X POST --data 'a=borrar' $UM/escribir; foto 23-escrito 1; c -X POST --data 'a=ok' $UM/escribir; sleep 6; foto 24-ciudades 0; t DPAD_CENTER; sleep 2
ir 4; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2; ir 3; busca "الطقس"; sleep 2; foto 25-teclado-ar 0; c -X POST --data-urlencode 't=وجدة' $UM/escribir; foto 26-escrito-ar 1; t DPAD_UP DPAD_UP; t DPAD_LEFT DPAD_LEFT DPAD_LEFT; foto 27-abajo 1; t BACK BACK; c -X POST $UM/inicio; foto 28-home-ar 4
echo "== dormir"; adb shell am start -n com.google.android.youtube.tv/com.google.android.apps.youtube.tv.activity.ShellActivity >/dev/null 2>&1; sleep 4; c -X POST "$UM/cuenta?q=dormir&m=1"; sleep 2; foto 29-aviso 0; sleep 62; quien "dormir"; foto 30-reposo 0; t DPAD_CENTER; sleep 2; quien "al despertar"
echo "== copia"; ir 3; busca "نسخة احت"; enlace; curl -s -o copia.zip $U/copia.zip; unzip -l copia.zip | tail -8; unzip -p copia.zip ajustes.json; echo; c --data-binary @copia.zip $U/recuperar; sleep 2; c $UM/datos
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
exit 0
