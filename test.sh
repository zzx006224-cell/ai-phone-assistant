# 规则测试：临时编译，在手机上运行后删除
set -e; . "$(dirname "$0")/env.sh"; cd "$R"; compile "$C/t.zip" Hand.java HandTest.java
adb push "$C/t.zip" //data/local/tmp/handtest.zip >/dev/null; rm -f "$C/t.zip"; adb shell 'CLASSPATH=/data/local/tmp/handtest.zip app_process / HandTest; r=$?; rm -f /data/local/tmp/handtest.zip; exit $r'
