# 随手记 (SnapLedger) — Android AI 记账应用

面向马来西亚日常消费场景的本地隐私记账应用（默认货币 **RM / MYR**，默认时区 **Asia/Kuala_Lumpur**），支持 **简体中文 / English / Bahasa Melayu** 三语实时切换。

## 核心功能

1. **付款通知自动记账（纯本地解析）**
   - 基于 Android `NotificationListenerService`，仅在手机本地解析用户勾选的银行或电子钱包（如 Touch 'n Go eWallet、Maybank MAE、GrabPay 等）通知，**绝不上传任何通知原文**。
   - 支持「直接入账」与「先确认」两种模式，自动忽略 OTP/TAC 验证码、广告与失败交易；电子钱包充值自动归类为账户转账，不重复计入支出。
2. **多引擎 AI 拍照识图、拆账与查账（自带配额 BYOK / 本地模型）**
   - 支持 **Google Gemini**、**OpenAI (GPT)**、**Anthropic (Claude)**、**DeepSeek** 以及本地/局域网 **Ollama**。
   - 支持自定义模型名称与 Base URL（含代理中转地址或 Ollama 局域网地址）；优先提取收据最终实付金额，并支持同笔消费智能去重合并。
3. **离线兜底能力**
   - 无网络或未配置 API Key 时仍可离线手动记账，并通过内置本地规则引擎支持基础一句话拆分与自然语言查账。
4. **翡翠液态玻璃 UI、桌面小组件与 120Hz 优化**
   - 支持 0%–80% 玻璃透明度调节、4 款桌面小组件（今日支出 `2×2`、快速记账 `4×1`、近七天支出 `4×2`、待确认账单 `4×2`），以及持久收起的悬浮导航菜单。

---

## 开源部署与多模型 API 配置说明（重要）

本仓库已**彻底移除开发者的 Firebase 配置与配额绑定**（不包含任何 `google-services.json` 或硬编码 API Key）。
每位用户均可在应用内自由选择以下任一引擎并填写**自己的配额**，绝不消耗作者额度：

| 服务商 | 默认推荐模型 | 拍照识图 | 默认接口地址 | 密钥要求 |
| :--- | :--- | :---: | :--- | :--- |
| **Gemini** | `gemini-3.8-flash` | 支持 | `https://generativelanguage.googleapis.com` | Google AI Studio API Key |
| **OpenAI (GPT)** | `gpt-6-luna` | 支持 | `https://api.openai.com` | `sk-...` |
| **Anthropic (Claude)** | `claude-sonnet-5-5` | 支持 | `https://api.anthropic.com` | `sk-ant-...` |
| **DeepSeek** | `deepseek-flash` | 支持（`deepseek-v4-pro` 仅文本） | `https://api.deepseek.com` | `sk-...` |
| **Ollama (本地/局域网)** | `qwen2.5vl` | 支持（需多模态模型） | `http://10.0.2.2:11434` / 局域网 IP | **无需 API Key** |

官方地址分别使用 Gemini Interactions、OpenAI Responses、Claude Messages、DeepSeek Chat Completions 和 Ollama Chat。Gemini 和 OpenAI 的官方请求均设置 `store: false`。OpenAI 兼容网关默认使用 Chat Completions，也可以填写完整的 `/responses` 地址。Gemini 兼容网关可填写 Base URL 使用 generateContent，或填写完整的 `/interactions` 地址。

升级时，应用会一次性替换官方默认地址下匹配的旧预设。自定义中转地址和自定义模型 ID 会保留。新配置的 Gemini 主模型在超时或暂时性服务错误时会尝试 `gemini-3.5-flash-lite`。

### 如何在应用内配置 API Key 或 Ollama

1. 打开 **随手记 / SnapLedger** → 底部 **设置 → AI 模型与 API Key（自带配额）**。
2. 在顶部选择你想使用的服务商（Gemini / GPT / Claude / DeepSeek / Ollama），页面下方附有对应服务商的 **4 步引导教程卡片**与官网直达按钮。
3. 输入地址和密钥后，点击 **读取服务端模型**，或手动填写模型 ID。**测试连接**验证文本回复，**测试收据识别**发送应用生成的示例收据，核对模型返回的 JSON 金额。测试使用所选模型的配额。
4. **真机连接电脑端 Ollama**：
   - 在电脑安装 Ollama 并拉取视觉模型：`ollama pull qwen2.5vl`（或纯文本 `ollama pull qwen2.5:7b`）。
   - 设置环境变量 `OLLAMA_HOST=0.0.0.0:11434` 后重启 Ollama，确保电脑防火墙放行 `11434` 端口。
   - 在应用内 Base URL 填入 `http://<电脑局域网IP>:11434`，留空 API Key，点击 **「测试连接」** → **「保存并设为当前」**。
5. 所有 API Key 均通过系统 `AndroidKeyStore`（AES-256-GCM）按服务商独立加密保存在本机私有存储中。

---

## 真机测试与构建说明

- **构建命令**：使用 Android Studio 或本地 Gradle 构建调试包：
  ```bash
  gradle assembleDebug
  ```
- **真机开启通知自动记账**：
  1. 安装到真机后，进入 **设置 → 前往开启通知使用权**，在系统设置中勾选「随手记」。
  2. 在 **设置 → 监听电子钱包与银行 App** 二级页面确认已勾选对应银行/钱包应用。
  3. 部分定制系统（MIUI/HyperOS、ColorOS、OneUI 等）需允许后台运行，以确保通知服务常驻。
- **添加桌面小组件**：长按手机桌面空白处 → 小组件 → 搜索 **随手记** / **SnapLedger** 即可添加四款桌面小组件。
