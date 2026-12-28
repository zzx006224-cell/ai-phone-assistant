// 真机场景测试：只用系统设置，不改任何设置。node scene.js
const { hand, phone, ADB } = require("./hand.js"), { execFileSync } = require("node:child_process"), D = phone(), st = "com.android.settings";
const adb = (...a) => execFileSync(ADB, ["-s", D, "shell", ...a], { encoding: "utf8" }), go = (steps, x = {}) => hand(D).do({ apps: [st], steps, ...x });
const top = [{ do: "open", app: st, until: { find: "." } }, { do: "scroll", to: "up" }, { do: "scroll", to: "up" }, { do: "scroll", to: "up" }];
let bad = 0; const is = (ok, name, r) => { if (!ok) bad++; console.log(ok ? "通过" : "失败", name, r && JSON.stringify({ stop: r.stop, at: r.at, why: r.why, ms: r.ms, total: r.total, mode: r.mode, screen: ok ? undefined : r.screen?.slice(0, 25) })); };
(async () => {
  let r = await go([...top, { do: "collect", find: "^显示|^声音|^电池", screens: 3, as: "k" }]); is(r.ok && r.k.length, "找设置项 " + r.k, r); const item = r.k?.[0];
  r = await go([...top, { do: "tap", find: `^${item}$`, until: { find: "亮度|音量|电量|铃声" } }, { do: "key", key: "back", until: { find: `^${item}$` } }]); is(r.ok, "进入子页面再返回", r);
  r = await go([{ do: "wait", find: "绝对不存在的文字", sec: 1 }]); is(r.stop === "timeout" && r.total < 1500, "找不到就按时停并带回屏幕内容", r);
  const p = go([{ do: "wait", find: "绝对不存在的文字", sec: 8 }]); setTimeout(() => adb("input", "keyevent", "3"), 500); r = await p; is(r.stop === "app", "中途被切走就停", r);
  r = await go([{ do: "read" }]); is(!(r.screen || []).length, "不在允许的应用里读不到内容", r);
  r = await go([{ do: "open", app: "com.taobao.taobao" }]); is(r.stop === "app", "不能打开没授权的应用", r);
  r = await go([{ do: "key", key: "enter" }]); is(r.stop === "confirm", "不会擅自按回车发送", r);
  r = await hand(D).do({ steps: [] }); is(r.ok === false, "没写允许应用就拒绝", r);
  r = await go([{ do: "wait", find: "(" }]); is(r.ok === false, "写错规则不崩溃", r);
  const h = hand(D); const q = h.do({ apps: [st], steps: [{ do: "sleep", ms: 3000 }] }); setTimeout(() => h.p.kill(), 300); r = await q; is(r.stop === "disconnected", "任务中断线能立刻知道", r);
  await new Promise(k => setTimeout(k, 1500)); is(!/ Hand$/m.test(adb("ps", "-A", "-o", "ARGS")), "断线后手机上没有残留");
  r = await go([...top.slice(0, 1)]); is(r.ok, "断线后自动重连", r); hand(D).close(); console.log(bad ? "有失败 " + bad : "全部通过");
})();
