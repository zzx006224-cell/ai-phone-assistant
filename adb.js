// 找到（或下载）adb，并把手机连接状态翻译成人能照做的提示
"use strict";
const fs = require("node:fs"), path = require("node:path"), os = require("node:os"), { execFileSync } = require("node:child_process");
const RUN = path.join(__dirname, ".runtime"), EXE = process.platform === "win32" ? "adb.exe" : "adb", LOCAL = path.join(RUN, "platform-tools", EXE);
const works = f => { try { execFileSync(f, ["version"], { stdio: "ignore", timeout: 8000, windowsHide: true }); return true; } catch { return false; } };
let found;
const findAdb = () => {
  if (found) return found; const sdk = p => p && path.join(p, "platform-tools", EXE);
  const L = [process.env.ADB, sdk(process.env.ANDROID_HOME), sdk(process.env.ANDROID_SDK_ROOT), sdk(process.env.LOCALAPPDATA && path.join(process.env.LOCALAPPDATA, "Android", "Sdk")), sdk(path.join(os.homedir(), "Library", "Android", "sdk")), sdk(path.join(os.homedir(), "Android", "Sdk")), LOCAL].filter(f => f && fs.existsSync(f));
  return found = L.find(works) || (works("adb") ? "adb" : null);
};
const adbPath = () => { const f = findAdb(); if (!f) throw new Error("没有找到 adb，请先运行安装程序：Windows 双击 install.bat，Mac/Linux 运行 bash install.sh"); return f; };
// Google 官方包：国内镜像优先，再试国际地址
const getAdb = async (say = () => {}) => {
  if (findAdb()) return found; const n = `platform-tools-latest-${{ win32: "windows", darwin: "darwin" }[process.platform] || "linux"}.zip`, zip = path.join(RUN, n); fs.mkdirSync(RUN, { recursive: true }); let err;
  for (const base of process.env.ADB_URL ? [process.env.ADB_URL] : ["https://googledownloads.cn/android/repository/", "https://dl.google.com/android/repository/"]) try {
    say("正在下载 adb：" + new URL(base).host); const r = await fetch(base + n, { signal: AbortSignal.timeout(180000) }); if (!r.ok) throw new Error("HTTP " + r.status);
    fs.writeFileSync(zip, Buffer.from(await r.arrayBuffer()));
    if (process.platform === "linux") execFileSync("unzip", ["-qo", zip, "-d", RUN]); else execFileSync(process.platform === "win32" ? path.join(process.env.SystemRoot || "C:\\Windows", "System32", "tar.exe") : "tar", ["-xf", zip, "-C", RUN], { windowsHide: true });
    fs.rmSync(zip, { force: true }); found = null; if (findAdb()) return found; throw new Error("解压后不能运行");
  } catch (e) { err = e; }
  throw new Error("adb 下载失败（" + (err?.message || "") + "）。可以手动下载 platform-tools，解压到 " + RUN);
};
const USB = "用数据线连接手机和电脑；手机上：设置→关于手机→连点 7 次“版本号”，再到“开发者选项”打开“USB 调试”（小米/红米还要打开“USB 调试（安全设置）”，OPPO/一加/真我还要打开“禁止权限监控”）";
const devices = () => {
  const L = execFileSync(adbPath(), ["devices"], { encoding: "utf8", timeout: 15000, windowsHide: true }).split(/\r?\n/).slice(1).map(x => /^(\S+)\s+(\S+)/.exec(x)).filter(m => m && !/^\*/.test(m[0])).map(m => ({ id: m[1], state: m[2] }));
  const has = s => L.some(x => x.state === s);
  L.hint = has("device") ? (L.filter(x => x.state === "device").length > 1 && !process.env.PHONE ? "连着多台手机，默认用第一台；可以用 device 参数指定" : "") : has("unauthorized") ? "手机上弹出了“允许 USB 调试吗”，请用户自己点允许，然后重试" : has("offline") ? "手机连接异常，请重新插拔数据线" : "没有找到手机。" + USB;
  return L;
};
module.exports = { findAdb, adbPath, getAdb, devices, USB, RUN };
