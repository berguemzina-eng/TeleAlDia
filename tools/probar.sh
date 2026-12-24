#!/bin/bash
A=es.telealdia.app; mkdir -p capturas
foto(){ sleep "${2:-2}"; adb exec-out screencap -p > capturas/$1.png; }
t(){ for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
ir(){ adb shell am start -n $A/.MainActivity --ei seccion $1 >/dev/null 2>&1; sleep 2; }
toca(){ python3 tools/toca.py "$@"; sleep 1.5; }
quien(){ echo "$1 => $(adb shell dumpsys activity activities | grep -m1 -oE 'mResumedActivity.* u0 [^ ]+' | sed 's/.* u0 //')"; }
L=com.google.android.tvlauncher; ver(){ adb shell dumpsys package $A | grep -m1 versionName; }
adb install TeleAlDia.apk; sleep 15; adb logcat -c; adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 10
ir 3; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 12; t HOME; sleep 3; quien "inicio"
echo "--- REPRODUCIR: otra app detras y cambio de la app sin ventana"
adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; t HOME; sleep 2; ir 1; quien "antes"
adb install -r anterior.apk >/dev/null; for k in 1 2 3 4 5 6; do quien "  segundo $((k*2))"; sleep 2; done; foto 1-reproducido 0
echo "--- CON EL ARREGLO"
adb shell pm enable $L >/dev/null; adb uninstall $A; adb install TeleAlDia.apk; adb shell appops set $A REQUEST_INSTALL_PACKAGES allow; echo "ANTES $(ver)"
adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 12
ir 3; toca corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 3
adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null; sleep 3; t HOME; sleep 2; ir 1; foto 2-lista
toca corto "Tele al Día"; toca corto "Buscar"; sleep 8
python3 - <<'P'
import subprocess,re
x=subprocess.run('adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml',shell=True,capture_output=True,text=True).stdout
n=[m for m in re.findall(r'<node[^>]*>',x) if 'text="Actualizar"' in m]
print('botones Actualizar',len(n)); a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n[-1]).groups()); subprocess.run(['adb','shell','input','tap',str((a+c)//2),str((b+d)//2)])
P
foto 3-ventana 10; quien "ventana"; toca corto "INSTALL"; toca corto "Install"; for k in 1 2 3 4 5 6; do quien "  segundo $((k*2))"; sleep 2; done; foto 4-terminado 0; echo "DESPUES $(ver)"
toca corto "OPEN"; toca corto "Open"; sleep 4; quien "tras Abrir"; foto 5-abierta 0; t HOME; sleep 2; quien "Inicio"
echo "FALLOS:"; adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime|ANR in" | head -40
echo "PROCESO: $(adb shell pidof $A)"
exit 0
