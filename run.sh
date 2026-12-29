#!/bin/bash
# Starts a small Windows program in the app on an emulator and records what happens.
set -x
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
sleep 30; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml $O/ui-start.xml
adb exec-out screencap -p > $O/00-start.png
adb shell dumpsys activity top | grep -m5 ACTIVITY
U=$(adb shell dumpsys package $P | grep -m1 -oE "(userId|appId)=[0-9]+" | cut -d= -f2); echo uid $U
G=/data/data/$P/CustomGames/OeziTest
adb shell mkdir -p $G; adb push game.exe $G/game.exe; echo '{"appId":4242}' > meta; adb push meta $G/.gamenative
adb shell chown -R $U:$U $(dirname $G); adb shell chmod -R 700 $(dirname $G); adb shell restorecon -R $(dirname $G); adb shell ls -laR $(dirname $G)
adb logcat -d > $O/logcat-start.txt; gzip -9 $O/logcat-start.txt; adb logcat -c
date > $O/launch.txt
adb shell am start -a $P.LAUNCH_GAME --ei app_id 4242 --es game_source CUSTOM_GAME -n $P/.MainActivity | tee -a $O/launch.txt
sleep 3; first=$(adb shell pidof $P | awk '{print $1}'); echo "pid $first" >> $O/launch.txt
[ -z "$first" ] && { echo "NEVER STARTED" >> $O/launch.txt; N=0; }
for i in $(seq 1 ${N:-36}); do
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
