#!/bin/bash
# Starts a small Windows program in the app on an emulator and records what happens.
set -x
ADB=$(command -v adb); adb() { timeout 120 "$ADB" "$@"; }
O=$PWD/out; mkdir -p $O; P=app.gamenative
adb wait-for-device; adb root; sleep 4; adb wait-for-device
adb shell getprop ro.product.cpu.abilist | tee $O/abi.txt
adb shell cmd gpu vkjson > $O/vulkan.json 2>&1
adb shell getprop | grep -iE "vulkan|hwui|egl|gltransport" > $O/gpuprops.txt
grep -m3 -E "deviceName|apiVersion" $O/vulkan.json || { echo "NO VULKAN DEVICE" > $O/launch.txt; adb logcat -d | grep -iE "vulkan|gfxstream|ranchu" | tail -60 > $O/vk.log; exit 0; }
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0
adb shell settings put global hidden_api_policy 1
[ -f before.apk ] && { adb install -g before.apk; adb shell am start -W -n $P/.MainActivity; sleep 15; adb shell am force-stop $P; echo "update over the old version:" > $O/install.txt; }
adb install -r -g app.apk 2>&1 | tee -a $O/install.txt
adb shell svc power stayon true; adb shell wm size 1080x2340; adb shell wm density 420
adb logcat -G 16M
adb shell pm grant $P android.permission.READ_LOGS; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
python3 seed.py; U=$(adb shell dumpsys package $P | grep -m1 -oE "(userId|appId)=[0-9]+" | cut -d= -f2)
D=/data/data/$P/files/datastore; adb shell mkdir -p $D; adb push w.pb $D/WinlatorPreferences.preferences_pb; adb shell chown -R $U:$U /data/data/$P/files; adb shell restorecon -R /data/data/$P; adb shell ls -laZ $D
adb shell am start -W -n $P/.MainActivity
# The stand-in launcher of the emulator freezes and covers everything with its dialog
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
sleep 30; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml $O/ui-start.xml
adb exec-out screencap -p > $O/00-start.png
adb shell dumpsys activity top | grep -m5 ACTIVITY
U=$(adb shell dumpsys package $P | grep -m1 -oE "(userId|appId)=[0-9]+" | cut -d= -f2); echo uid $U
# A walk through the pages: every tap leaves a picture
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; }
tap() { for n in 1 2 3; do dump; xy=$(python3 find.py u.xml "$1") && break; sleep 3; done; [ -z "$xy" ] && { echo "NOT FOUND $1" >> $O/walk.txt; return 1; }; adb shell input tap $xy; echo "tapped $1 at $xy" >> $O/walk.txt; sleep ${2:-4}; }
pic() { adb exec-out screencap -p > $O/w-$1.png; adb shell pidof $P >> $O/walk.txt || echo "DIED at $1" >> $O/walk.txt; }
G=/data/data/$P/CustomGames/OeziTest
adb shell mkdir -p $G; adb push game.exe $G/game.exe; echo '{"appId":4242}' > meta; adb push meta $G/.gamenative
adb shell chown -R $U:$U $(dirname $G); adb shell chmod -R 700 $(dirname $G); adb shell restorecon -R $(dirname $G); adb shell ls -laR $(dirname $G)
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity; sleep 15
tap "Skip login" 8; tap You 4; tap Settings 6; tap "Look and language" 5; pic 01-language; adb shell input keyevent BACK; sleep 2; adb shell input keyevent BACK; sleep 3
adb logcat -d > $O/logcat-start.txt; gzip -9 $O/logcat-start.txt; adb logcat -c
date > $O/launch.txt
adb shell am start -a $P.LAUNCH_GAME --ei app_id 4242 --es game_source CUSTOM_GAME -n $P/.MainActivity | tee -a $O/launch.txt
sleep 3; first=$(adb shell pidof $P | awk '{print $1}'); echo "pid $first" >> $O/launch.txt
[ -z "$first" ] && { echo "NEVER STARTED" >> $O/launch.txt; N=0; }
state() { set +x; echo "== $1"; date; adb shell dumpsys activity services $P | grep -E "ServiceRecord|isForeground|foregroundId" ; adb shell "ps -A -o PID,PPID,S,OOM_SCORE_ADJ,NAME 2>/dev/null || ps -A" | grep -iE "$P|wine|box64|pulse|\.exe|fex" ; adb shell dumpsys activity activities | grep -m2 -E "topResumedActivity|ResumedActivity"; set -x; } >> $O/background.txt 2>/dev/null
# While the game screen is up (the Windows program itself cannot run here and ends after a while)
for w in $(seq 1 60); do adb logcat -d -s app.gamenative | grep -q "Starting up XServerScreen" && break; sleep 3; done; sleep 8
state "game in front"; adb shell cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > $O/w-20-notification.png; adb shell cmd statusbar collapse; sleep 1
adb shell am start -a android.settings.SETTINGS; sleep 30; state "behind another app"; adb exec-out screencap -p > $O/w-23-behind.png
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $P/.MainActivityAliasDefault; sleep 5; state "back"; adb exec-out screencap -p > $O/w-24-back.png
for i in $(seq 1 ${N:-24}); do
  sleep 10; now=$(adb shell pidof $P)
  [ $((i%3)) = 1 ] && adb exec-out screencap -p > $O/$(printf %02d $i).png
  echo "$((i*10))s pid=$now" >> $O/launch.txt
  case " $now " in *" $first "*) ;; *) echo "THE APP DIED after $((i*10))s" >> $O/launch.txt; adb exec-out screencap -p > $O/dead.png; break;; esac
done
adb logcat -d -v threadtime > $O/logcat.txt
adb logcat -d -b crash > $O/crash.txt
adb shell dumpsys activity exit-info $P > $O/exit.txt
adb pull /data/tombstones $O/ ; adb pull /data/media/0/Android/data/$P/files/crash_logs $O/
adb shell ps -A | tail -40 > $O/ps.txt
adb shell ls -la /data/data/$P/files /data/data/$P/files/imagefs > $O/files.txt
gzip -9 $O/logcat.txt; du -sh $O; exit 0
