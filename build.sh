# 编译手机端程序 hand.zip：bash build.sh
set -e; . "$(dirname "$0")/env.sh"; cd "$R"; compile hand.zip Hand.java; ls -la hand.zip | cut -c30-
