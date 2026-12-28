// 安装：准备 adb → 检查手机 → 接入 AI 软件。node setup.js 逐步引导；node setup.js --check 只检查；node setup.js --add cursor,codex 不提问直接接入（给 AI 自动安装用，all 表示已发现的全部）
"use strict";
const fs = require("node:fs"), path = require("node:path"), os = require("node:os");
if (+process.versions.node.split(".")[0] < 18) { console.error("Node.js 太旧，需要 18 以上"); process.exit(1); }
const { getAdb, devices } = require("./adb.js"), { call, closeAll } = require("./tools.js"), rl = require("node:readline/promises").createInterface({ input: process.stdin, output: process.stdout });
const ai = process.argv.indexOf("--add"), ADD = ai > 0 ? (process.argv[ai + 1] || "all").toLowerCase().split(",") : null, CHECK = process.argv.includes("--check") || !!ADD, H = process.env.PHONE_HOME || os.homedir(), AD = process.env.PHONE_HOME ? path.join(H, "AppData", "Roaming") : process.env.APPDATA || "", INDEX = path.join(__dirname, "index.js"), ENTRY = { command: process.execPath, args: [INDEX] };
let closed = false; rl.on("close", () => { closed = true; }); const q = async s => closed ? "" : (await Promise.race([rl.question(s), new Promise(k => rl.once("close", () => k("")))])).trim(), yes = async s => /^(y|yes|是|好)$/i.test(await q(s + " (y/n) "));
const APPS = [["Cursor", "cursor", path.join(H, ".cursor", "mcp.json")], ["Windsurf", "windsurf", path.join(H, ".codeium", "windsurf", "mcp_config.json")], ["Gemini CLI", "gemini", path.join(H, ".gemini", "settings.json")], ["通义 Qwen Code", "qwen", path.join(H, ".qwen", "settings.json")],
  ["Claude 桌面版", "claude-desktop", process.platform === "darwin" ? path.join(H, "Library", "Application Support", "Claude", "claude_desktop_config.json") : path.join(AD, "Claude", "claude_desktop_config.json")], ["Codex", "codex", path.join(H, ".codex", "config.toml")]];
const add = f => {      // 只加自己这一项，先备份；看不懂的文件不动
  const old = fs.existsSync(f) ? fs.readFileSync(f, "utf8").replace(/^\uFEFF/, "") : ""; let out;
  if (f.endsWith(".toml")) { if (/^\s*\[mcp_servers\.("?)phone-assistant\1\]/m.test(old)) return "已经接好了"; out = old + (old && !old.endsWith("\n") ? "\n" : "") + `\n[mcp_servers.phone-assistant]\ncommand = ${JSON.stringify(ENTRY.command)}\nargs = ${JSON.stringify(ENTRY.args)}\n`; }
  else { let o; try { o = old.trim() ? JSON.parse(old) : {}; } catch { return "配置文件里有看不懂的内容，没有改动，请手动添加"; } (o.mcpServers ||= {})["phone-assistant"] = ENTRY; out = JSON.stringify(o, null, 2) + "\n"; }
  if (old) fs.writeFileSync(f + ".bak-phone", old); fs.writeFileSync(f, out); return "接好了，重启这个软件后生效";
};
(async () => {
  console.log("\n手机助手安装\n\n第 1 步：准备 adb"); const adb = await getAdb(s => console.log("  " + s)); console.log("  好了：" + adb);
  console.log("\n第 2 步：连接手机"); let L = devices(), good = false;
  while (!L.some(d => d.state === "device")) { console.log("  " + L.hint); if (CHECK || closed || /^s/i.test(await q("  弄好后按回车重试，输入 s 跳过："))) break; L = devices(); }
  if (L.some(d => d.state === "device")) { let r = JSON.parse((await call("phone_status")).content[0].text); while (!r.ready && !CHECK && !closed) { console.log("  " + r.tell_user); if (/^s/i.test(await q("  弄好后按回车重试，输入 s 跳过："))) break; r = JSON.parse((await call("phone_status")).content[0].text); }
    if (r.ready) { r = JSON.parse((await call("phone_do", { apps: ["com.android.settings"], steps: [{ do: "open", until: { find: "." } }, { do: "scroll", to: "down" }, { do: "read", max: 5 }] })).content[0].text); good = r.ok; console.log(r.ok ? "  手机操作正常（刚才打开了“设置”试了一下）" : "  试操作没成功：" + r.why); } else console.log("  " + r.tell_user); }
  if (!CHECK) {
    console.log("\n第 3 步：接入 AI 软件"); const found = APPS.filter(([, , f]) => fs.existsSync(path.dirname(f)));
    for (const [n, , f] of found) if (await yes(`  发现 ${n}，要接入吗？`)) try { console.log("    " + add(f)); } catch (e) { console.log("    没有成功：" + e.message); }
  }
  if (ADD) { console.log("\n第 3 步：接入 AI 软件"); const bad = ADD.filter(k => k !== "all" && !APPS.some(x => x[1] === k)); if (bad.length) { console.log("  不认识：" + bad.join("、") + "。可以写：" + APPS.map(x => x[1]).join("、") + "、all"); process.exitCode = 2; }
    for (const [n, k, f] of APPS) { const here = fs.existsSync(path.dirname(f)); if (!ADD.includes(k) && !(ADD.includes("all") && here)) continue; if (!here) { console.log(`  ${n}：没有找到这个软件的配置文件夹，没有改动`); process.exitCode = 2; continue; } try { console.log(`  ${n}：${add(f)}`); } catch (e) { console.log(`  ${n}：没有成功，${e.message}`); process.exitCode = 2; } } }
  console.log(`\nClaude Code：在终端运行 claude mcp add -s user phone-assistant -- "${ENTRY.command}" "${INDEX}"`);
  console.log("\n其他支持 MCP 的软件（Trae、Cherry Studio、VS Code、Cline、Dify 等），把这段粘贴到它的 MCP 设置里：\n" + JSON.stringify({ mcpServers: { "phone-assistant": ENTRY } }, null, 2));
  console.log("\n没有这类软件：运行 chat（Windows 双击 chat.bat），用 DeepSeek、通义千问、Kimi、智谱、豆包等的密钥直接对话。\n");
  if (CHECK && !good) process.exitCode ||= 1;      // 让 AI 能看出手机没连好
  rl.close(); closeAll(); setTimeout(() => process.exit(), 300);
})().catch(e => { console.error("\n安装没有完成：" + e.message); process.exit(1); });
