#!/bin/bash
A=es.telealdia.app; L=com.google.android.tvlauncher; REAL=$(which adb)
adb(){ timeout 25 "$REAL" "$@"; }
if [ $MODO != sin-app ]; then
  adb install TeleAlDia.apk; adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null 2>&1; adb shell monkey -p $A -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; sleep 9
  adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; sleep 2; python3 tools/toca.py corto "Usarla como"; adb shell pm disable-user --user 0 $L; sleep 11
fi
if [ $MODO = con-funcion ]; then
  adb shell am start -n $A/.MainActivity --ei seccion 3 >/dev/null; sleep 2; python3 tools/toca.py corto "Salir siempre"; adb shell appops set $A SYSTEM_ALERT_WINDOW allow
fi
adb shell input keyevent HOME; sleep 2
("$REAL" logcat -b all -v time > flujo.txt 2>&1 &)
bien=0; mal=0
for k in $(seq 1 32); do
  adb shell am start -n com.android.tv.settings/.MainSettings >/dev/null 2>&1; sleep 1
  adb shell input keyevent POWER; sleep 4
  a=$(date +%s); adb shell input keyevent WAKEUP; r=$?; d=$(( $(date +%s) - a ))
  if [ $r = 124 ] || [ $d -gt 8 ]; then mal=$((mal+1)); echo "[$MODO] COLGADO en el apagado $k (r=$r, $d s)"; echo "--- ultimo registro"; tail -25 flujo.txt | cut -c1-170; echo "--- consola"; timeout 10 "$REAL" emu avd status; sleep 5
    timeout 10 "$REAL" emu event send EV_KEY:KEY_POWER:1 EV_KEY:KEY_POWER:0; sleep 6; adb shell echo "[$MODO] revive tras pulsar el boton fisico" || { echo "[$MODO] no revive"; break; }
  else bien=$((bien+1)); fi
  sleep 1
done
echo "[$MODO] RESULTADO bien=$bien colgados=$mal"
grep -ciE "PM: suspend entry|Freezing user space" flujo.txt | sed "s/^/[$MODO] suspensiones del nucleo: /"
exit 0
