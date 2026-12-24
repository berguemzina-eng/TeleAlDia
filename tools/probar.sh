#!/bin/bash
A=es.telealdia.app; L=com.google.android.tvlauncher; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.8; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 1.5; }
inicio(){ t HOME; sleep 4; echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
adb install -r TeleAlDia.apk; sleep 15; adb logcat -c
echo "INICIOS:"; adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
ir 3; foto 1-antes 12
t DPAD_DOWN DPAD_CENTER; foto 2-falta-un-paso 3
inicio "A) activada, sin tocar la de fabrica"
echo "set-home: $(adb shell cmd package set-home-activity $A/.BotonInicio)"; inicio "B) con set-home-activity"
adb shell pm disable-user --user 0 $L; inicio "C) de fabrica desactivada"; foto 3-boton-inicio
sleep 25; echo "estado antes: $(adb shell pm list packages -d | tr "\n" " ")"; adb reboot; sleep 10; adb wait-for-device; for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 25
echo "estado despues: $(adb shell pm list packages -d | tr "\n" " ")"; echo "D) tras reiniciar => $(adb shell dumpsys activity activities | grep -m1 mResumedActivity)"; foto 4-tras-reiniciar
inicio "E) boton Inicio tras reiniciar"
ir 3; foto 5-es-la-tuya; t DPAD_DOWN DPAD_CENTER; foto 6-proteccion
adb install -r TeleAlDia.apk; sleep 5; inicio "F) tras actualizar la app"
ir 1; t BACK BACK; sleep 2; echo "G) atras => $(adb shell dumpsys activity activities | grep -m1 mResumedActivity)"
adb shell pm enable $L; sleep 3; inicio "H) recuperada la de fabrica"
ir 3; foto 7-recuperada
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
