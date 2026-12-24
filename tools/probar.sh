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
cp tools/f1.jpg tools/f2.jpg .
adb install anterior.apk; adb logcat -c; adb logcat -G 8M
echo "== foto con la version anterior"; ir 4; toca corto "Enviar una foto"; enlace; c --data-binary @f1.jpg $U; sleep 2
adb install -r TeleAlDia.apk; sleep 1; hora America/Los_Angeles; adb shell appops set $A SYSTEM_ALERT_WINDOW allow
t DPAD_UP; ir 0; foto 1-inicio-es; ir 4; foto 2-diseno-es; for i in 1 2 3 4 5 6; do t DPAD_DOWN; done; foto 3-diseno-abajo-es
echo "== album"; ir 4; t DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; toca corto "Enviar fotos" ; foto 4-qr-fotos 1; enlace
c --data-binary @f2.jpg $U; c --data-binary @tools/toca.py $U; c http://127.0.0.1:$P/000000; foto 5-qr-recibida 1; c -X POST $U/fin; sleep 2; foto 6-tras-fotos
echo "== tiempo"; ir 3; toca corto "El tiempo"; adb shell input text Oujda; t ENTER; sleep 5; foto 7a-ciudades 0; t DPAD_CENTER; sleep 2; foto 7-pantalla-es
echo "== mando"; ir 3; t DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; toca corto "Mando desde"; foto 8-qr-mando 1; enlace; UM=$U; c $U/ | head -c 60; echo; curl -s $U/apps | head -c 700; echo; Q=$(curl -s $U/apps | python3 -c "import json,sys;print(json.load(sys.stdin)[0]['p'])"); curl -s "$U/cartel?p=$Q" | file -; t BACK
quien "antes de abrir"; c -X POST "$UM/abrir?p=$Q"; sleep 4; quien "abierta $Q desde el movil"; c -X POST $UM/inicio; sleep 2; quien "inicio desde el movil"; c -X POST "$UM/volumen?d=1"; c "$UM/abrir?p=$Q"; c -X POST "$UM/abrir?p=no.existe"
sleep 4; foto 9-escritorio-es 3
echo "== PIN y mando"; ir 3; t DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; toca corto "PIN para ni"; pin; pin; sleep 1; for x in "" "&pin=0000" "&pin=1234"; do c -X POST "$UM/abrir?p=com.android.vending$x"; sleep 1; done; quien "con PIN bueno"; for i in 1 2 3 4 5; do curl -s -X POST "$UM/abrir?p=com.android.vending&pin=9999"; echo -n " "; done; c -X POST "$UM/abrir?p=com.android.vending&pin=1234"
sleep 31; ir 3; pin
echo "== copia"; toca corto "Copia de seg"; [ -z "$(python3 tools/toca.py url | grep -v nada)" ] && { for k in 1 2 3 4 5 6 7 8 9; do t DPAD_DOWN; done; toca corto "Copia de seg"; }; foto 10-qr-copia 1; enlace; curl -s -o copia.zip -w '%{http_code}\n' $U/copia.zip; unzip -l copia.zip; unzip -p copia.zip ajustes.json; echo; c --data-binary @f1.jpg $U/recuperar
python3 - <<'P'
import zipfile,json
z=zipfile.ZipFile('copia.zip'); d=json.loads(z.read('ajustes.json')); d.update({'diseno.idioma':'ar','diseno.tema':1,'escritorio.favoritas':'com.android.vending','escritorio.ocultas':['#entrada:HDMI 3'],'pin.huella':'x'})
o=zipfile.ZipFile('copia2.zip','w'); [o.writestr(n,z.read(n)) for n in z.namelist() if n.startswith('fotos')]; o.writestr('ajustes.json',json.dumps(d)); o.writestr('../../malo.jpg','x'); o.close()
P
c --data-binary @copia2.zip $U/recuperar; sleep 3; foto 11-recuperada-ar
echo "== arabe"; ir 0; foto 12-inicio-ar; ir 1; foto 13-actualizar-ar; ir 2; foto 14-acelerar-ar; ir 3; foto 15-pantalla-ar; t DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; foto 16-pantalla-ar2; ir 4; foto 17-diseno-ar; ir 5; foto 18-acerca-ar; t DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; foto 19-acerca-ar2
ir 3; t DPAD_RIGHT; foto 20-menu-foco-ar; t DPAD_UP DPAD_LEFT; foto 21-vuelta-foco-ar
for k in 1 2 3 4 5 6 7 8 9 10; do t DPAD_DOWN; done; foto 21b-pantalla-abajo-ar; toca corto "نسخة احت"; foto 21c-qr-ar 1; t BACK; t HOME
ir 3; toca corto "اجعلها"; adb shell pm disable-user --user 0 $L; sleep 3; t DPAD_UP; t HOME; sleep 5; foto 22-escritorio-ar; toca largo "Play Store"; foto 24-pin-ar; pin; foto 25-menu-ar; t BACK
echo "== sin internet"; adb shell svc wifi disable; sleep 8; foto 26-sin-red 0; adb shell svc wifi enable; sleep 9; foto 27-vuelve-red 0; quien "red"
echo "== turno de fotos"; adb shell cmd alarm set-time $(( ($(date +%s)+600)*1000 )); adb shell date; sleep 64; foto 28a-otra-foto
echo "== noche"; hora Asia/Tokyo; sleep 65; foto 28b-noche; quien "noche"; ir 3; pin; foto 29-pantalla-noche; hora America/Los_Angeles; t HOME; sleep 3; foto 29b-otra-vez-dia
echo "== encender"; ir 3; pin; for k in 1 2 3 4; do t DPAD_DOWN; done; toca corto "الظهور دائ"; adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 2; t POWER; sleep 5; t WAKEUP; sleep 2; adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 3; quien "tras encender"; c $UM/apps | tail -c 60
echo "== salvapantallas"; hora Asia/Tokyo; adb shell settings put secure screensaver_components $A/.Salvapantallas; adb shell am start -n com.android.systemui/.Somnambulator >/dev/null; foto 30-salva 5; sleep 58; foto 31-salva2; t BACK
echo "SIN TRADUCIR:"; adb logcat -d | grep SinTraducir | sed 's/.*SinTraducir *: //' | sort | uniq -c | sort -rn | head -50
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | grep -v svc | grep -A12 -B2 telealdia | head -40
adb logcat -d | grep -E "telealdia.*(Exception|leaked)" | tail -5
exit 0
