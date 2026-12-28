#!/usr/bin/env bash
# Mac / Linux 安装。bash install.sh；bash install.sh chat 直接对话
cd "$(dirname "$0")" || exit 1; ok() { "$1" -e "process.exit(+process.versions.node.split('.')[0]>=18?0:1)" 2>/dev/null; }
N=node; if ! ok "$N"; then N=$PWD/.runtime/node/bin/node; if ! ok "$N"; then
  os=$(uname -s | tr A-Z a-z); case $(uname -m) in arm64|aarch64) a=arm64;; *) a=x64;; esac; mkdir -p .runtime
  for b in https://registry.npmmirror.com/-/binary/node/latest-v22.x/ https://nodejs.org/dist/latest-v22.x/; do echo "下载 Node.js：$b"
    l=$(curl -fsSL "$b"SHASUMS256.txt | grep -E "node-v[0-9.]+-$os-$a\.tar\.gz$") || continue; f=${l##* }; curl -fL "$b$f" -o ".runtime/$f" || continue
    s=$( (sha256sum ".runtime/$f" 2>/dev/null || shasum -a 256 ".runtime/$f") | cut -d' ' -f1); [ "$s" = "${l%% *}" ] || { echo 校验不通过; rm -f ".runtime/$f"; continue; }
    rm -rf .runtime/node; mkdir .runtime/node; tar -xzf ".runtime/$f" -C .runtime/node --strip-components 1; rm -f ".runtime/$f"; break; done; fi; fi
ok "$N" || { echo "请先自己安装 Node.js 18 以上"; exit 1; }
if [ "$1" = chat ]; then shift; exec "$N" chat.js "$@"; fi; exec "$N" setup.js "$@"
