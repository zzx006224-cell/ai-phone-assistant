// MCP 服务，零依赖。默认标准输入输出；node index.js --http [端口] 为只限本机的网络方式
"use strict";
const { TOOLS, GUIDE, call, warm, closeAll, config, save } = require("./tools.js"), VERSIONS = ["2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05"], VER = require("./package.json").version;
const init = p => ({ protocolVersion: VERSIONS.includes(p?.protocolVersion) ? p.protocolVersion : VERSIONS[0], capabilities: { tools: {} }, serverInfo: { name: "phone-assistant", version: VER }, instructions: GUIDE });
const handle = async (m, ask) => {
  if (m.method === "initialize") return init(m.params); if (m.method === "ping") return {}; if (m.method === "tools/list") return { tools: TOOLS };
  if (m.method === "tools/call") return call(m.params?.name, m.params?.arguments, ask); throw Object.assign(new Error("不支持的方法：" + m.method), { code: -32601 });
};
const reply = async (m, ask) => { try { return { jsonrpc: "2.0", id: m.id, result: await handle(m, ask) }; } catch (e) { return { jsonrpc: "2.0", id: m.id, error: { code: e.code || -32603, message: e.message } }; } };

function stdio() {
  let buf = "", canAsk = false, n = 0, open = true; const wait = new Map(), busy = new Set(), send = o => open && process.stdout.write(JSON.stringify(o) + "\n");
  // 弹窗问用户本人，不经过 AI
  const ask = q => new Promise(ok => { const id = "ask" + ++n, t = setTimeout(() => { wait.delete(id); ok(false); }, 180000); wait.set(id, r => { clearTimeout(t); ok(r?.result?.action === "accept" && r.result.content?.同意 !== false); });
    send({ jsonrpc: "2.0", id, method: "elicitation/create", params: { message: q, requestedSchema: { type: "object", properties: { 同意: { type: "boolean", title: "同意", description: "选“是”才会继续", default: false } }, required: ["同意"] } } }); });
  const got = async m => {
    if (m.method === undefined) { const f = wait.get(m.id); wait.delete(m.id); return f?.(m); }
    if (m.id === undefined) { if (m.method === "notifications/initialized") setImmediate(warm); if (m.method === "notifications/cancelled" && busy.has(m.params?.requestId)) closeAll(); return; }
    if (m.method === "initialize") canAsk = !!m.params?.capabilities?.elicitation; busy.add(m.id); const r = await reply(m, canAsk ? ask : undefined); busy.delete(m.id); send(r);
  };
  process.stdin.setEncoding("utf8"); process.stdin.on("data", d => { buf += d; for (let i; (i = buf.indexOf("\n")) >= 0;) { const l = buf.slice(0, i).trim(); buf = buf.slice(i + 1); if (!l) continue; let m; try { m = JSON.parse(l); } catch { send({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "不是 JSON" } }); continue; } [].concat(m).forEach(got); } });
  const bye = () => { open = false; closeAll(); setTimeout(() => process.exit(0), 200); }; process.stdin.on("end", bye); process.stdout.on("error", bye); process.on("SIGINT", bye); process.on("SIGTERM", bye);
}
function http(port) {
  const c = config(), key = process.env.PHONE_KEY || (c.http_key ||= require("node:crypto").randomBytes(18).toString("base64url")); if (!process.env.PHONE_KEY) save(c);
  const same = s => { const a = Buffer.from(String(s || "")), b = Buffer.from(key); return a.length === b.length && require("node:crypto").timingSafeEqual(a, b); };
  require("node:http").createServer((q, s) => {
    const end = (n, o) => { s.writeHead(n, { "Content-Type": "application/json; charset=utf-8" }); s.end(o === undefined ? "" : JSON.stringify(o)); };
    if (!/^(127\.0\.0\.1|localhost)(:\d+)?$/.test(q.headers.host || "") || q.headers.origin && !/^https?:\/\/(127\.0\.0\.1|localhost)(:\d+)?$/.test(q.headers.origin)) return end(403, { error: "只允许本机访问" });
    if (!same((q.headers.authorization || "").replace(/^Bearer /, ""))) return end(401, { error: "密钥不对" }); if (q.url.split("?")[0] !== "/mcp") return end(404); if (q.method !== "POST") return end(405);
    let b = ""; q.setEncoding("utf8"); q.on("data", d => { b += d; if (b.length > 1e6) q.destroy(); }); q.on("end", async () => { let m; try { m = JSON.parse(b); } catch { return end(400, { error: "不是 JSON" }); } if (m.id === undefined || !m.method) return end(202); end(200, await reply(m)); });
  }).on("error", e => { console.error("启动失败：" + e.message); process.exit(1); }).listen(port, "127.0.0.1", () => { console.error(`地址 http://127.0.0.1:${port}/mcp\n请求头 Authorization: Bearer <config.json 里的 http_key>\n不要把密钥发给别人，也不要把端口开放到外网`); warm(); });
  for (const e of ["SIGINT", "SIGTERM"]) process.on(e, () => { closeAll(); setTimeout(() => process.exit(0), 200); });
}
const i = process.argv.indexOf("--http"); if (i > 0) http(+process.argv[i + 1] || 8770); else stdio();
