#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ver(){ adb shell dumpsys package com.limelight | grep -m1 versionName; }
echo "ANDROID $(adb shell getprop ro.build.version.release)"
adb install anterior.apk; echo "ANTERIOR: $(adb shell dumpsys package $A | grep -m1 versionName)"
adb install -r TeleAlDia.apk; echo "ENCIMA: $(adb shell dumpsys package $A | grep -m1 versionName)"
adb shell dumpsys package $A | grep -m1 -E "flags=\["; adb shell dumpsys package $A | sed -n '/requested permissions/,/install permissions/p'
ls vieja; adb install vieja/*.apk; echo "ANTES: $(ver)"
adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
adb logcat -c; sleep 20
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null
foto 1-inicio 12
t DPAD_CENTER; foto 2-buscado 15
t DPAD_DOWN DPAD_CENTER; foto 3-descargando 1; foto 4-confirmar 25
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"[^>]*focused="[a-z]+"' | grep -oE 'text="[^"]+"|focused="true"' | tr '\n' ' '; echo
t DPAD_RIGHT DPAD_CENTER; foto 5-tras-instalar 15; echo "DESPUES: $(ver)"
adb shell am start -n $A/.MainActivity --ei seccion 2 >/dev/null; foto 5b-acelerar
t BACK; adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; foto 6-mipantalla
t DPAD_DOWN DPAD_CENTER; foto 7-activada 3
adb shell dumpsys activity activities | grep -m1 mResumedActivity
echo "MENU:"; adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER | grep -i telealdia
t HOME; foto 8-boton-inicio 4
adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; sleep 2; t DPAD_CENTER; foto 9-escritorio 4
adb shell input swipe 250 270 250 270 1500; foto 10-opciones
t BACK HOME; adb shell am start -a android.intent.action.ALL_APPS >/dev/null 2>&1; foto 11-todas 4
echo "RED:"; adb logcat -d -s TeleAlDia | head -30; adb shell date; adb shell dumpsys connectivity | grep -m3 -iE "Active default|NetworkAgentInfo"
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
