#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.6; done; }
echo "ANDROID $(adb shell getprop ro.build.version.release) $(adb shell getprop ro.build.characteristics)"
adb install -r TeleAlDia.apk
echo "EN EL MENU DE LA TELE:"; adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER | grep -i telealdia
adb logcat -c
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1
foto 0-arranque 1; foto 1-inicio 4; foto 2-tras-buscar 25
# menu: subir del todo a la izquierda y recorrer secciones
t DPAD_LEFT; t DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP
t DPAD_DOWN DPAD_CENTER; foto 3-actualizar
t DPAD_DOWN DPAD_CENTER; foto 4-acelerar
t DPAD_DOWN DPAD_CENTER; foto 5-mipantalla
t DPAD_RIGHT DPAD_DOWN DPAD_CENTER; foto 6-activar 3
adb shell dumpsys activity activities | grep -m3 -iE "mResumedActivity|topResumed"
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER | grep -i telealdia
t HOME; foto 7-boton-inicio 3
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -n $A/.BotonInicio; foto 8-escritorio 4
adb shell am start -W -n $A/.MainActivity --ei seccion 4; foto 9-android
adb shell am start -W -n $A/.MainActivity --ei seccion 5; foto 10-fuentes
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -60
echo "PROCESO: $(adb shell pidof $A)"
adb shell dumpsys jobscheduler | grep -m2 "$A/.TrabajoSemanal"
exit 0
