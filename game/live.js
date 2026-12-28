// mobile-live：复用 mobile-mcp（Apache-2.0，mobile-next）的全部工具，追加连续录屏与多指连续操作。不修改原安装。
"use strict";
const path = require("node:path"), { spawn } = require("node:child_process"), { createRequire } = require("node:module");
const LIB = process.env.MOBILE_MCP_LIB || [__dirname, path.join(__dirname, "..", "..", "mobile-mcp")].map(d => path.join(d, "node_modules", "@mobilenext", "mobile-mcp", "lib")).find(d => require("node:fs").existsSync(d));
if (!LIB) { console.error("缺少依赖：请先在本目录运行 npm install"); process.exit(1); }
const up = createRequire(path.join(LIB, "index.js"));
const { serveStdio } = up("@modelcontextprotocol/server/stdio"), { z } = up("zod");
const base = up("./server.js"), { Mobilecli } = up("./mobilecli.js"), { getJpegDimensions } = up("./jpeg.js");
const { hand, closeAll } = require("../hand.js");
const sleep = ms => new Promise(r => setTimeout(r, ms)), KEEP_MS = 12000, MAX_LOOP_MS = 120000;

class Live {
  constructor(device, fps, scale) { Object.assign(this, { device, fps, scale, frames: [], total: 0, gen: 0, on: true, note: "", held: new Set() }); this.stream(); this.touch(); }
  stream() {
    const p = this.sp = spawn(new Mobilecli().getPath(), ["screencapture", "--device", this.device, "-f", "mjpeg", "--fps", String(this.fps), "--scale", String(this.scale)], { stdio: ["ignore", "pipe", "ignore"] });
    let buf = Buffer.alloc(0), need = -1;
    p.stdout.on("data", d => {
      buf = buf.length ? Buffer.concat([buf, d]) : d;
      for (;;) {
        if (need < 0) { const h = buf.indexOf("\r\n\r\n"); if (h < 0) return; const m = /Content-Length:\s*(\d+)/i.exec(buf.toString("latin1", 0, h)); buf = buf.subarray(h + 4); if (!m) continue; need = +m[1]; }
        if (buf.length < need) return;
        const now = Date.now(); this.frames.push({ t: now, jpg: Buffer.from(buf.subarray(0, need)) }); this.total++; buf = buf.subarray(need); need = -1;
        while (this.frames.length > 1 && now - this.frames[0].t > KEEP_MS) this.frames.shift();
      }
    });
    p.on("error", e => { this.note = String(e); });
    p.on("exit", () => { if (this.on) setTimeout(() => this.on && this.stream(), 800); });
  }
  touch() { const h = this.h = hand(this.device); this.ready = h.ready; this.kt = setInterval(() => this.send("K"), 500); }
  get dead() { return this.h.dead; }
  send(s) { this.h.send(s); }
  // 一个步骤列表；gen 变化（来了新指令）就立刻中断
  async play(steps, gen) {
    for (const s of steps) {
      if (gen !== this.gen) return false;
      const f = s.finger ?? (s.do === "tap" ? 1 : 0), ms = s.ms ?? (s.do === "tap" ? 40 : s.do === "swipe" ? 300 : 0);
      const wait = async n => { const e = Date.now() + n; while (Date.now() < e && gen === this.gen) await sleep(Math.min(20, Math.max(1, e - Date.now()))); };
      if (s.do === "wait") await wait(s.ms ?? 100);
      else if (s.do === "tap") { this.send(`D ${f} ${s.x} ${s.y}`); await wait(ms); this.send(`U ${f}`); this.held.delete(f); await sleep(12); }
      else if (s.do === "hold") { if (this.held.has(f)) this.send(`M ${f} ${s.x} ${s.y}`); else { this.send(`D ${f} ${s.x} ${s.y}`); this.held.add(f); } await wait(ms); }
      else if (s.do === "release") { this.send(s.finger === undefined ? "X" : `U ${f}`); s.finger === undefined ? this.held.clear() : this.held.delete(f); }
      else if (s.do === "swipe") {
        this.send(`D ${f} ${s.x} ${s.y}`); const t0 = Date.now();
        for (let k = 0; k < 1 && gen === this.gen;) { k = Math.min(1, (Date.now() - t0) / ms); this.send(`M ${f} ${Math.round(s.x + (s.x2 - s.x) * k)} ${Math.round(s.y + (s.y2 - s.y) * k)}`); await sleep(10); }
        this.send(`U ${f}`); this.held.delete(f);
      }
    }
    return gen === this.gen;
  }
  pick(from, n) {
    let c = this.frames.filter(f => f.t >= from); if (!c.length) c = this.frames.slice(-1); if (c.length <= n) return c;
    return n === 1 ? [c.at(-1)] : Array.from({ length: n }, (_, i) => c[Math.round(i * (c.length - 1) / (n - 1))]);
  }
  show(from, n, head) {
    const pics = this.pick(from, n), now = Date.now(), out = [];
    const last = this.frames.at(-1), sec = this.frames.filter(f => now - f.t < 1000).length;
    let info = `${head} fps=${sec} total=${this.total}` + (last ? ` newest=${now - last.t}ms ago` : " no frame yet (screen off?)");
    if (last) { const d = getJpegDimensions(last.jpg); info += `. Frames are ${d.width}x${d.height}; tap coordinates = frame x,y * ${(1 / this.scale).toFixed(3)}`; }
    const note = this.note || this.h.note; if (note) { info += `. Warning: ${note}`; this.note = this.h.note = ""; }
    if (this.loop) info += ". A background loop is running";
    out.push({ type: "text", text: info });
    for (const f of pics) out.push({ type: "text", text: `t=-${((now - f.t) / 1000).toFixed(2)}s` }, { type: "image", data: f.jpg.toString("base64"), mimeType: "image/jpeg" });
    return { content: out };
  }
  stop() { this.on = false; this.gen++; this.send("X"); clearInterval(this.kt); this.sp.kill(); }
}
const lives = new Map();
const get = d => { const l = lives.get(d); if (!l) throw new Error("Call live_start first"); return l; };
const dev = z.string().describe("Device id from mobile_list_available_devices");
const step = z.object({ do: z.enum(["tap", "hold", "release", "swipe", "wait"]), x: z.number().optional(), y: z.number().optional(), x2: z.number().optional(), y2: z.number().optional(), ms: z.number().min(0).max(10000).optional(), finger: z.number().int().min(0).max(9).optional() })
  .refine(s => !["tap", "hold", "swipe"].includes(s.do) || (s.x !== undefined && s.y !== undefined), "x and y are required")
  .refine(s => s.do !== "swipe" || (s.x2 !== undefined && s.y2 !== undefined), "x2 and y2 are required");

function create() {
  const s = base.createMcpServer();
  const reg = (name, description, shape, cb) => s.registerTool(name, { title: name, description, inputSchema: z.object(shape) }, async a => { try { return await cb(a); } catch (e) { return { isError: true, content: [{ type: "text", text: String(e.message || e) }] }; } });
  reg("live_start", "Start continuous screen streaming and a persistent multi-touch connection (Android). Frames of the last 12 seconds are buffered, so live_look returns at once and shows motion.", { device: dev, fps: z.number().int().min(1).max(60).default(20), scale: z.number().min(0.1).max(1).default(0.35) }, async a => {
    lives.get(a.device)?.stop(); const l = new Live(a.device, a.fps, a.scale); lives.set(a.device, l);
    await Promise.race([l.ready, sleep(6000).then(() => { throw new Error("touch agent did not start"); })]);
    for (let i = 0; i < 60 && !l.frames.length; i++) await sleep(100);
    return l.show(0, 1, "started");
  });
  reg("live_look", "See what happened on screen over the last seconds as several frames, oldest first. Immediate; does not interrupt running actions.", { device: dev, seconds: z.number().min(0).max(12).default(1.5), frames: z.number().int().min(1).max(8).default(3) }, async a => get(a.device).show(Date.now() - a.seconds * 1000, a.frames, "look"));
  reg("live_act", "Run touch steps with no pauses between them, and return frames from while they ran. Coordinates are screen pixels. Fingers are independent: 'hold' keeps finger 0 (default) down across calls (send hold again to move it), 'tap' uses finger 1, so you can move and tap together. Set loop_ms to keep repeating the steps in the background and return immediately, so the device keeps acting while you think; the next live_act replaces it. A loop always ends at loop_ms and then lifts all fingers.",
    { device: dev, steps: z.array(step).min(1).max(100), loop_ms: z.number().int().min(100).max(MAX_LOOP_MS).optional(), frames: z.number().int().min(1).max(8).default(3), settle_ms: z.number().min(0).max(5000).default(150) }, async a => {
      const l = get(a.device); if (l.dead) throw new Error("Touch agent is gone, call live_start again");
      const gen = ++l.gen, t = Date.now(); l.loop = false;
      if (a.loop_ms) {
        l.loop = true; const end = t + a.loop_ms;
        (async () => { while (gen === l.gen && Date.now() < end) { await l.play(a.steps, gen); await sleep(1); } if (gen === l.gen) { l.loop = false; l.send("X"); l.held.clear(); } })();
        await sleep(a.settle_ms); return l.show(t, a.frames, `looping for ${a.loop_ms}ms`);
      }
      const done = await l.play(a.steps, gen); const ran = Date.now() - t; await sleep(a.settle_ms); return l.show(t, a.frames, `${done ? "done" : "interrupted"} in ${ran}ms`);
    });
  reg("live_stop", "Lift all fingers, stop any loop and end streaming.", { device: dev }, async a => { get(a.device).stop(); lives.delete(a.device); return { content: [{ type: "text", text: "stopped" }] }; });
  return s;
}
const bye = () => { for (const l of lives.values()) l.stop(); closeAll(); setTimeout(() => process.exit(0), 250); };
process.on("SIGINT", bye); process.on("SIGTERM", bye); process.stdin.on("end", bye); process.stdin.on("close", bye);
serveStdio(create, { onerror: e => console.error(e) });
