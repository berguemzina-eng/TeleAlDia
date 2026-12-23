#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 1.5; }
ver(){ adb shell dumpsys package com.limelight | grep -m1 versionName; }
echo "ANDROID $(adb shell getprop ro.build.version.release)"
adb install anterior.apk; echo "ANTERIOR: $(adb shell dumpsys package $A | grep -m1 versionName)"
adb install -r TeleAlDia.apk; echo "ENCIMA: $(adb shell dumpsys package $A | grep -m1 versionName)"
adb shell dumpsys package $A | sed -n '/requested permissions/,/install permissions/p'
adb install vieja/*.apk; echo "ANTES: $(ver)"
adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
adb logcat -c; sleep 20
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1
foto 1-inicio 12
t DPAD_CENTER; foto 2-actualizar 15
t DPAD_DOWN DPAD_CENTER; sleep 25; t DPAD_RIGHT DPAD_CENTER; foto 3-instalada 15; echo "DESPUES: $(ver)"
ir 2; foto 4-acelerar
ir 4; foto 5-diseno
t DPAD_RIGHT DPAD_CENTER; foto 6-oceano 3
t DPAD_DOWN DPAD_CENTER; foto 7-fondo 3
ir 3; t DPAD_CENTER; foto 8-escritorio 4
ir 4; t DPAD_DOWN DPAD_RIGHT DPAD_CENTER; sleep 2; foto 9-tras-fondo; ir 3; t DPAD_CENTER; foto 10-escritorio2 4
ir 4; t DPAD_RIGHT DPAD_CENTER; sleep 2; t DPAD_RIGHT DPAD_CENTER; sleep 2; ir 5; foto 11-android
ir 6; foto 12-fuentes; ir 7; foto 13-acerca
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
