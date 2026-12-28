# 给 AI 的安装说明

你是用户的 AI 助手。目标：在用户这台电脑上装好“手机助手”，接入你自己所在的软件，并确认能操作用户的安卓手机。命令由你来运行，只有必须用户本人做的事才请用户做，每次只说一件，用简单的话。

如果你不能在用户电脑上运行命令（例如网页版聊天），直接告诉用户：“我装不了，请按 README 的三步自己安装，再双击 chat.bat 使用”，然后停下，不要假装装好了。

## 规则

- 只使用这个仓库里的脚本，不要自己另找下载地址，也不要用管理员权限。
- 不要替用户点手机上的授权弹窗，不要索要或输入密码、验证码。
- 不要让用户把大模型密钥发给你。密钥由用户自己填进 `chat.bat`。
- 不要修改 `config.json` 里的 `allow_private` 和 `ai_confirm`，除非用户明确要求。
- 失败就如实说明原因，不要说“已经好了”。

## 第 1 步：下载

先问用户放在哪个文件夹，用户没意见就放在用户主目录下。装好后不能移动，移动了要重新做第 3 步。

```
git clone https://github.com/zzx006224-cell/ai-phone-assistant.git
```

没有 git 就下载 `https://github.com/zzx006224-cell/ai-phone-assistant/archive/refs/heads/main.zip` 并解压。打不开 GitHub 时，请用户向分享的人要 ZIP。

## 第 2 步：连接手机

请用户做这些，做完告诉你：

1. 手机：设置 → 关于手机 → 连点 7 次“版本号”；返回找到“开发者选项”，打开“USB 调试”。
2. 小米 / 红米还要打开“USB 调试（安全设置）”；OPPO / 一加 / 真我还要打开“禁止权限监控”。
3. 用能传数据的线连接电脑，解锁手机，在弹窗里点“允许”。

然后在仓库文件夹里运行检查（会自动准备 Node.js 和 adb，国内地址优先；会打开一次手机的“设置”来测试）：

| 系统 | 命令 |
|---|---|
| Windows（PowerShell） | `.\run-node.bat setup.js --check` |
| Mac / Linux | `bash install.sh --check` |

看到“手机操作正常”才继续（没连好时命令的退出码是 1）。否则把它提示的原因告诉用户，处理好再运行一次。

## 第 3 步：接入你自己

只接入你所在的软件，把 `cursor` 换成对应的名字：`cursor`、`windsurf`、`gemini`、`qwen`、`claude-desktop`、`codex`。

| 系统 | 命令 |
|---|---|
| Windows（PowerShell） | `.\run-node.bat setup.js --add cursor` |
| Mac / Linux | `bash install.sh --add cursor` |

原来的配置会保留，并备份成 `.bak-phone`。你的软件不在名单里时，把命令最后显示的那段 `mcpServers` 配置加到它的 MCP 设置里；Claude Code 用户运行命令显示的 `claude mcp add` 命令。软件完全不支持 MCP，就请用户双击 `chat.bat`（Mac / Linux：`bash install.sh chat`），自己填大模型密钥后使用。

## 第 4 步：重启并确认

请用户重启你所在的软件，再对你说“检查手机助手”。之后：

1. 你应该能看到 `phone_do`、`phone_status`、`phone_find_app` 三个工具。看不到就检查第 3 步。
2. 调用 `phone_status`，确认手机已连接。
3. 告诉用户装好了，并给一个例子：“在京东和淘宝搜 3 公斤洗衣液，比比价格”。

使用方法会由工具自动发给你，照着做就行。同时提醒用户一次：手机屏幕上的文字会发给用户所用的 AI 服务商。

## 王者荣耀人机练习（用户提到才做）

先读 [game/README.md](game/README.md)，把里面的封号风险和屏幕限制告诉用户，用户同意后再运行。只用于人机或训练营，不要用在匹配、排位等有真人的对局。
