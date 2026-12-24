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
c -X POST --data-binary @f3.jpg "$UM/cumple?n=$(q 'Sara')&d=$((10#$D))&m=$((10#$MM))"; c -X POST "$UM/cumple?n=$(q 'سيدي أحمد')&d=$((10#$D))&m=$((10#$MM))"; c -X POST "$UM/cumple?n=Mal&d=31&m=2"; c -X POST "$UM/cumple?n=Otro&d=1&m=6"
c -X POST --data 'r=Casa Wifi&p=clave;de:prueba' $UM/invitados; c -X POST $UM/inicio; sleep 7; foto 1-cumple 0; t DPAD_CENTER DPAD_CENTER; sleep 2; quien "tras cumple"; toca corto "Wifi para"; foto 4-wifi 1; t BACK
echo "== fotos, videos y musica"; ir 4; busca "Enviar fotos y"; enlace; c --data-binary @f1.jpg "$U?n=Atardecer"; c --data-binary @tools/v2.mp4 "$U?v=1&n=Vertical"; c -X POST $U/fin; sleep 3; ir 4; busca "Música del"; toca corto "Enviar canciones"; enlace; c --data-binary @tools/cancion.mp3 "$U?n=$(q 'Canción de prueba')"; c -X POST $U/fin; sleep 2; ir 4; busca "Música del"; foto 8-diseno 1; t BACK
suena(){ adb shell dumpsys audio | sed -n '/players:/,/ducked/p' | grep -c "state:started"; }
ir 4; busca "Ver el "; sleep 3; echo "con foto suenan $(suena)"; sleep 7; echo "con video mudo suenan $(suena)"; t DPAD_CENTER; sleep 1; foto 14-video-pausa 0; t DPAD_UP DPAD_UP; foto 15-video-entero 1; t DPAD_CENTER; sleep 8; echo "otra vez foto $(suena)"; t DPAD_CENTER; sleep 1; echo "en pausa $(suena)"; t BACK; sleep 1; echo "fuera $(suena)"; quien "al salir"
echo "== teclado"; adb shell ime enable $A/.Teclado; adb shell ime set $A/.Teclado; sleep 1; ir 3; busca "El tiempo"; sleep 1; foto 20-dialogo 0; adb shell dumpsys input_method | grep -E "mCurMethodId|mInputShown|mServedView|mShowRequested" | head; t DPAD_CENTER DPAD_CENTER; sleep 2; foto 21-teclado 0; adb shell dumpsys input_method | grep -E "mCurMethodId|mInputShown|mServedView|mShowRequested|mInputViewStarted|mDecorViewVisible" | head; toca corto "Nombre de la"; foto 21b-tras-tocar 1; c -X POST --data-urlencode 't=Ouj' $UM/escribir; t DPAD_RIGHT DPAD_RIGHT DPAD_DOWN DPAD_CENTER; foto 22-teclado-mando 1; t DPAD_LEFT DPAD_LEFT DPAD_CENTER DPAD_CENTER; c -X POST --data 'a=borrar' $UM/escribir; foto 23-escrito 1; c -X POST --data 'a=ok' $UM/escribir; sleep 6; foto 24-ciudades 0; toca corto "Oujda"; sleep 1
ir 4; toca corto "العربية"; LADO=DPAD_LEFT; sleep 2; ir 3; busca "الطقس"; sleep 1; toca corto "اسم المدينة"; foto 25-teclado-ar 1; c -X POST --data-urlencode 't=وجدة' $UM/escribir; foto 26-escrito-ar 1; t DPAD_UP DPAD_UP; t DPAD_LEFT DPAD_LEFT DPAD_LEFT; foto 27-abajo 1; t BACK BACK
adb shell am start -n com.android.vending/com.google.android.finsky.tvmainactivity.TvMainActivity >/dev/null 2>&1; adb shell am start -a android.settings.WIFI_SETTINGS >/dev/null 2>&1; sleep 3; quien "otra app"
echo "== copia"; ir 3; busca "نسخة احت"; enlace; curl -s -o copia.zip $U/copia.zip; unzip -l copia.zip | tail -8; unzip -p copia.zip ajustes.json; echo; c --data-binary @copia.zip $U/recuperar; sleep 2; c $UM/datos
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -30
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40; adb logcat -d | grep -iE "InputMethodManagerService|InputMethodService|Teclado" | tail -12
exit 0
