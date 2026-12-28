# 改完 policy.py 后必跑：模拟不通过就不要上手机
cd "$(dirname "$0")"; PYTHONIOENCODING=utf-8 python simnew.py && echo 模拟通过 || { echo 模拟失败; exit 1; }
