# 公共环境：自动找 Android SDK、Java 和临时目录。本机特殊路径写在 local.env（不会上传），例如 JAVA_BIN=D:/xxx/jbr/bin
R=$(cd "$(dirname "${BASH_SOURCE[0]}")" && (pwd -W 2>/dev/null || pwd)); [ -f "$R/local.env" ] && . "$R/local.env"
K=${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}; K=${K//\\//}
B=${JAVA_BIN:-${JAVA_HOME:+$JAVA_HOME/bin}}; [ -n "$B" ] || B=$(dirname "$(command -v javac)")
PF=$(ls -d "$K"/platforms/android-* | sort -V | tail -1)/android.jar; D8=$(ls -d "$K"/build-tools/* | sort -V | tail -1)/lib/d8.jar
C=$R/.cache; mkdir -p "$C"; export TMP=$C TEMP=$C
adb() { "$K/platform-tools/adb" ${PHONE:+-s "$PHONE"} "$@"; }
# compile 输出.zip 源文件...
compile() { local out=$1 o=$C/classes; shift; rm -rf "$o"; mkdir -p "$o"; "$B/javac" -encoding UTF-8 -nowarn --release 11 -cp "$PF" -d "$o" "$@" 2>&1 | grep -vE '^(Note|注)' || true
  ls "$o"/*.class >/dev/null 2>&1 || { echo "编译失败，$out 没有更新"; return 1; }
  "$B/java" -cp "$D8" com.android.tools.r8.D8 --release --min-api 29 --lib "$PF" --output "$out" "$o"/*.class; rm -rf "$o"; }
