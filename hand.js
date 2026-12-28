// 电脑端：每台手机一条常驻连接（adb 标准输入输出）。命令行用法：node hand.js 任务.json（多个任务按顺序执行）
"use strict";
const path = require("node:path"), fs = require("node:fs"), { spawn, execFileSync } = require("node:child_process");
const { adbPath, devices } = require("./adb.js");
const REMOTE = "/data/local/tmp/hand.zip", all = new Map();
class Hand {
  constructor(device) {
    this.device = device; this.wait = new Map(); this.n = 0; this.note = "";
    const ADB = adbPath(); execFileSync(ADB, ["-s", device, "push", path.join(__dirname, "hand.zip"), REMOTE], { stdio: "ignore", timeout: 10000 });
    const p = this.p = spawn(ADB, ["-s", device, "shell", `CLASSPATH=${REMOTE} app_process / Hand`], { stdio: ["pipe", "pipe", "ignore"] });
    let buf = ""; p.stdout.setEncoding("utf8"); p.stdin.on("error", () => {});
    this.ready = new Promise((ok, no) => {
      const t = setTimeout(() => no(new Error("手机端程序没有启动")), 8000);
      p.stdout.on("data", d => { buf += d; for (let i; (i = buf.indexOf("\n")) >= 0;) { const l = buf.slice(0, i).trim(); buf = buf.slice(i + 1); if (l === "READY") { clearTimeout(t); ok(); } else if (l === "HOLD") this.more?.(); else if (l[0] === "{") this.answer(l); else if (l) this.note = l; } });
      p.on("exit", () => { this.dead = true; clearTimeout(t); all.delete(device); no(new Error("手机连接已断开")); for (const w of this.wait.values()) w({ ok: false, stop: "disconnected", why: "手机连接已断开" }); this.wait.clear(); });
    });
    this.ready.catch(() => {});
  }
  answer(l) { let o; try { o = JSON.parse(l); } catch { return; } const k = o.id ?? this.wait.keys().next().value, w = this.wait.get(k); if (w) { this.wait.delete(k); w(o); } }
  send(s) { if (!this.dead) this.p.stdin.write(s + "\n"); }
  async do(task, ms = 60000) {
    await this.ready; if (this.dead) return { ok: false, stop: "disconnected", why: "手机连接已断开" }; const id = ++this.n, t = process.hrtime.bigint();
    const r = await new Promise(ok => { let k; const over = () => { this.wait.delete(id); this.close(); ok({ ok: false, stop: "timeout", why: "超过总时限，已断开并松手" }); }, arm = x => { clearTimeout(k); k = setTimeout(over, x); }; arm(ms); this.more = () => arm(ms + 65000);      // 来电暂停：时限顺延
      this.wait.set(id, o => { clearTimeout(k); ok(o); }); this.send(JSON.stringify({ ...task, id })); });
    r.pc = Math.round(Number(process.hrtime.bigint() - t) / 1e5) / 10; delete r.id; return r;
  }
  close() { this.dead = true; all.delete(this.device); try { this.p.stdin.end(); } catch {} }
}
const hand = d => { let h = all.get(d); if (!h || h.dead) all.set(d, h = new Hand(d)); return h; };
const closeAll = () => { for (const h of all.values()) h.close(); };
// 没指定 PHONE 时用第一台已连接的手机
const phone = () => { const l = devices(), d = process.env.PHONE || l.find(x => x.state === "device")?.id; if (!d) throw new Error(l.hint); return d; };
module.exports = { Hand, hand, closeAll, phone, get ADB() { return adbPath(); } };
if (require.main === module) (async () => {
  const q = JSON.parse(fs.readFileSync(process.argv[2] || 0, "utf8")), d = phone();
  const t = Date.now(), h = hand(d); await h.ready; console.error(`连接 ${Date.now() - t}ms`);
  for (const x of [].concat(q)) console.log(JSON.stringify(await hand(d).do(x), null, 1)); closeAll();
})().catch(e => { console.error(e.message); process.exit(1); });
