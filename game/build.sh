# 编译并推送游戏用的手机端程序
set -e; . "$(dirname "$0")/../env.sh"; cd "$R/game"; compile agent.zip Agent.java; adb push agent.zip //data/local/tmp/hokagent.zip
