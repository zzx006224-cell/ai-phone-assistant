// 自带的对话程序：任何兼容 OpenAI 接口的大模型都能用。node chat.js，或 node chat.js "任务"
"use strict";
const { TOOLS, GUIDE, call, warm, closeAll, config, save } = require("./tools.js"), rl = require("node:readline/promises").createInterface({ input: process.stdin, output: process.stdout });
const AI = [["DeepSeek", "https://api.deepseek.com"], ["通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1"], ["Kimi", "https://api.moonshot.cn/v1"], ["智谱 GLM", "https://open.bigmodel.cn/api/paas/v4"], ["豆包（火山方舟）", "https://ark.cn-beijing.volces.com/api/v3"], ["硅基流动", "https://api.siliconflow.cn/v1"], ["本机 Ollama（内容不出电脑）", "http://127.0.0.1:11434/v1"], ["其他（自己填地址）", ""]];
let done = false; rl.on("close", () => { done = true; }); const q = async s => done ? "" : (await Promise.race([rl.question(s), new Promise(k => rl.once("close", () => k("")))])).trim();
const api = async (ai, p, body) => { const r = await fetch(ai.base.replace(/\/+$/, "") + p, { method: body ? "POST" : "GET", headers: { "Content-Type": "application/json", ...(ai.key ? { Authorization: "Bearer " + ai.key } : {}) }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(180000) }), t = await r.text(); if (!r.ok) throw new Error(({ 401: "密钥不对", 402: "账户余额不足", 404: "地址或模型名不对", 429: "请求太频繁或额度用完" }[r.status] || "接口出错") + `（${r.status}）` + t.slice(0, 200)); return JSON.parse(t); };
async function setup() {
  console.log("选择大模型："); AI.forEach(([n], i) => console.log(`  ${i + 1}. ${n}`)); const p = AI[+(await q("序号：")) - 1]; if (!p) throw new Error("没有这个序号"); const ai = { base: p[1] || await q("接口地址（以 /v1 之类结尾）：") };
  if (!/^https:\/\/|^http:\/\/(127\.0\.0\.1|localhost)[:/]/.test(ai.base)) throw new Error("地址要用 https，本机地址除外"); if (!/127\.0\.0\.1|localhost/.test(ai.base)) ai.key = await q("密钥（只存在这台电脑的 config.json 里）：");
  try { const m = (await api(ai, "/models")).data.map(x => x.id); if (m.length) console.log("可用模型：" + m.slice(0, 40).join("  ")); } catch (e) { console.log("没能列出模型：" + e.message); }
  ai.model = await q("模型名（要支持工具调用）："); if (!ai.model) throw new Error("没有写模型名"); ai.vision = /^y/i.test(await q("这个模型能看图吗？(y/n) ")); save({ ...config(), ai }); return ai;
}
const tools = TOOLS.map(t => ({ type: "function", function: { name: t.name, description: t.description, parameters: t.inputSchema } })), ask = async s => /^(y|yes|是|好|可以)$/i.test(await q(`\n【需要你决定】${s} (y/n) `));
async function turn(ai, msgs) {
  for (let n = 0; n < 40; n++) {
    let k = 0; for (let i = msgs.length - 1; i > 0; i--) { const m = msgs[i]; if (m.role === "tool" && ++k > 5 && m.content.length > 400) m.content = m.content.slice(0, 400) + "…（较早的结果已省略）"; if (Array.isArray(m.content) && k > 1) m.content = "（较早的截图已省略）"; }
    const m = (await api(ai, "/chat/completions", { model: ai.model, messages: msgs, tools })).choices?.[0]?.message; if (!m) throw new Error("模型没有回答"); msgs.push(m); if (m.content) console.log("\n" + m.content);
    if (!m.tool_calls?.length) return; const pics = [];
    for (const c of m.tool_calls) { let a, r; try { a = JSON.parse(c.function.arguments || "{}"); } catch { r = { content: [{ type: "text", text: "参数不是正确的 JSON，请重写" }] }; }
      if (!r) { process.stdout.write(`\n[手机] ${c.function.name} ${(a.steps && Array.isArray(a.steps) ? a.steps.map(s => s.do).join("→") : "")}`); r = await call(c.function.name, a, ask); console.log(r.isError ? " 停下" : " 完成"); }
      msgs.push({ role: "tool", tool_call_id: c.id, content: r.content.filter(x => x.type === "text").map(x => x.text).join("\n") + (r.content.some(x => x.type === "image") && !ai.vision ? "\n（截到了图，但当前模型不能看图）" : "") }); if (ai.vision) pics.push(...r.content.filter(x => x.type === "image")); }
    if (pics.length) msgs.push({ role: "user", content: [{ type: "text", text: "这是刚才的截图" }, ...pics.map(p => ({ type: "image_url", image_url: { url: `data:${p.mimeType};base64,${p.data}` } }))] });
  }
  console.log("\n步骤太多，先停下。要继续请告诉我。");
}
(async () => {
  const once = process.argv.slice(2).filter(x => x !== "--setup").join(" "); let ai = config().ai; if (!ai || process.argv.includes("--setup")) ai = await setup(); warm();
  const msgs = [{ role: "system", content: "你是手机助手，用中文简短回答。\n" + GUIDE }]; if (!once) console.log(`\n已接入 ${ai.model}。直接说要在手机上做什么，输入 q 退出，换模型用 --setup。\n提醒：手机屏幕上的文字会发给这个模型的服务商。`);
  while (true) { const s = once || await q("\n你："); if (!s && done || /^(q|quit|exit|退出)$/i.test(s)) break; if (s) { const keep = msgs.length; msgs.push({ role: "user", content: s }); try { await turn(ai, msgs); } catch (e) { console.log("\n出错：" + e.message); msgs.length = keep; if (once) process.exitCode = 1; } } if (once) break; }
  rl.close(); closeAll(); setTimeout(() => process.exit(), 300);
})().catch(e => { console.error("\n" + e.message); process.exit(1); });
