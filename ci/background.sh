P=com.klee.volumelockr
sh() { adb shell "$@"; }
vol() { sh cmd media_session volume --stream 3 --get | grep -oE "volume is [0-9]+" | grep -oE "[0-9]+"; }
check() { sh cmd media_session volume --stream 3 --set 12 >/dev/null; sleep 2; a=$(vol); for i in 1 2 3 4 5 6 7 8; do sh input keyevent 24; done; sleep 2; echo "RESULT $1: set12->$a keys->$(vol) (limit 5) pid=$(sh pidof $P)"; }
adb install -r app/build/outputs/apk/debug/*.apk
sh pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
sh cmd notification allow_dnd $P
cat > /tmp/s.xml <<'X'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><string name="schedules_key">[{&quot;id&quot;:&quot;a&quot;,&quot;name&quot;:&quot;t&quot;,&quot;isEnabled&quot;:true,&quot;startMinute&quot;:0,&quot;endMinute&quot;:0,&quot;days&quot;:[1,2,3,4,5,6,7],&quot;maxVolumes&quot;:{&quot;3&quot;:5}}]</string></map>
X
adb push /tmp/s.xml /data/local/tmp/s.xml; sh chmod 644 /data/local/tmp/s.xml
sh "run-as $P mkdir -p shared_prefs; run-as $P cp /data/local/tmp/s.xml shared_prefs/volumelockr_schedules.xml"
sh cmd media_session volume --stream 3 --set 12; echo "RESULT before: $(vol)"
sh am start -W -n $P/.ui.MainActivity; sleep 5
check in-app
sh input keyevent 3; sleep 3; check home
sh am start -a android.settings.SETTINGS; sleep 5; check other-app
sleep 75; check after-75s
sh dumpsys activity services $P | grep -E "isForeground|startRequested|ServiceRecord" | sed 's/^/RESULT /'
T=$(sh am stack list | grep $P | grep -oE "taskId=[0-9]+" | head -1 | cut -d= -f2); echo "RESULT task $T"
sh am stack remove $T; sleep 5; check swiped-away
sh "kill -9 \$(pidof $P)" 2>/dev/null; sh "run-as $P kill -9 \$(pidof $P)"; sleep 8; check process-killed
sh logcat -d | grep -E "AndroidRuntime|VolumeService|AudioHardening|ForegroundService" | tail -25 | sed 's/^/LOG /'
