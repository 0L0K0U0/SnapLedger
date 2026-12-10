# 随手记 · SnapLedger

[简体中文](#zh-cn) · [English](#en) · [模型预设 / Model presets](#model-presets)

<a id="zh-cn"></a>

## 简体中文

SnapLedger 是面向马来西亚日常消费场景的 Android 记账应用，默认货币为 MYR（RM），默认时区为 `Asia/Kuala_Lumpur`。界面支持简体中文、繁體中文、English、Bahasa Melayu、Bahasa Indonesia 和ภาษาไทย。

### 下载与安装

需要 Android 7.0（API 24）或以上版本。在 [GitHub Releases](https://github.com/0L0K0U0/SnapLedger/releases) 打开测试版，在 **Assets** 下载 `app-debug.apk`。这是调试签名的预发布包。若手机上已有签名不同的版本，Android 会拒绝覆盖安装。卸载或清除应用数据前，请先导出重要账单。

### 自动记账

1. 进入 **设置 → 自动记账**，为 SnapLedger 开启系统的「通知使用权」。
2. 启用自动记账，勾选实际发送通知的银行或钱包 App，例如 TNG eWallet、ShopeePay、Maybank MAE 或 AmOnline。
3. 按需选择「直接入账」或「先确认」。刚启用新通知来源时，可先用「先确认」检查金额和收支方向。
4. 漏记时，在首页顶部下拉后松手，或到设置点「立即监测一次」。补查面向最近 24 小时内、仍在系统通知栏、来自已勾选 App 的通知。

### 使用注意事项

- **通知要先到达手机。** 检查付款 App 自己的交易通知是否开启。重启或后台受限时，通知监听的恢复时间由 Android 管理。SnapLedger 会尝试重连并补查仍在通知栏的消息。
- **先保留疑似漏记的通知。** 如果 SnapLedger 之前没有保存该通知，且它已从系统通知栏清除，补查无法找回。可以核对银行或钱包的交易记录后手动补记。
- **待确认列表可能包含非交易通知。** 当前版本会把部分未识别消息保留在本机备注中，包括可能含有验证码的通知。确认前请核对内容，分享截图、账单或 CSV 前请遮盖敏感信息。
- **内部转账不改变总结余。** 开启「内部转账」后，已确认的内部转账会等额计入本月收入和支出。TNG 转出和 ShopeePay 转入金额相同，仍应核对是否属于同一笔。
- **CSV 用于留存账单。** 从账单页导出时会使用当前筛选结果。导出前可清除筛选以包含全部账单。CSV 是账单副本，其用途不同于完整应用备份。

### AI 与隐私

付款通知使用设备上的规则解析，无需模型 API Key。没有网络时，仍可手动记账，并使用基础的本地文本拆分与查询。应用也提供今日支出、快速记账、近七天支出和待确认账单四种桌面小组件。

在 **设置 → AI 模型与 API Key** 可配置 Gemini、OpenAI、Claude、DeepSeek 或 Ollama。支持填写模型 ID、读取服务端模型、自定义 Base URL，以及用生成的示例收据测试识图。API Key 通过 Android Keystore 支持的加密机制保存在设备上。使用 AI 收据识别、拆账或查账时，所选服务或网关会收到相关请求内容，按服务商规则处理并消耗你配置的额度。看图需选择支持图片输入的模型。

手机连接电脑上的 Ollama 时，将 Base URL 设为 `http://<电脑局域网IP>:11434`。电脑需允许手机通过可信局域网访问该端口。标准本地 Ollama 配置可留空 API Key。

### 本地构建

使用 Android Studio 或 Gradle 9.3.1，安装项目指定的 Android SDK 36.1。Debug 构建读取项目根目录的 `debug.keystore`。保留原有密钥可让同签名的测试版本覆盖安装。

~~~bash
gradle :app:assembleDebug :app:testDebugUnitTest
~~~

APK 输出至 `debug/build/outputs/apk/debug/app-debug.apk`。本地测试和真机测试源码分别位于 `debug/src/test/` 和 `debug/src/androidTest/`。

---

<a id="en"></a>

## English

SnapLedger is an Android expense tracker designed for everyday spending in Malaysia. It defaults to MYR (RM) and the `Asia/Kuala_Lumpur` time zone. The interface supports Simplified Chinese, Traditional Chinese, English, Malay, Indonesian, and Thai.

### Download and install

Android 7.0 (API 24) or newer is required. Open a test release on [GitHub Releases](https://github.com/0L0K0U0/SnapLedger/releases) and download `app-debug.apk` under **Assets**. This is a debug-signed pre-release. Android blocks in-place updates when the installed app and the APK use different signing keys. Export important transactions before uninstalling the app or clearing its data.

### Automatic recording

1. In **Settings → Auto Recording**, grant SnapLedger Android notification access.
2. Enable automatic recording and select the bank or wallet apps that actually post your alerts, such as TNG eWallet, ShopeePay, Maybank MAE, or AmOnline.
3. Choose direct recording or confirmation first. When enabling a new source, use confirmation first to check the amount and whether the transaction is money in or money out.
4. For a missed payment, pull down and release at the top of Home, or run a manual check from Settings. SnapLedger checks notifications from selected apps that are still in the notification shade and were posted within the last 24 hours.

### Important notes

- **The payment app must post the alert.** Make sure transaction alerts are enabled in the bank or wallet app. Android controls when the listener reconnects after a restart or background restriction. SnapLedger requests a reconnect and checks notifications still in the shade.
- **Keep alerts for missed payments in the shade.** If SnapLedger did not save the alert before it was cleared, the manual check cannot retrieve it. Check your bank or wallet history and enter the transaction manually if needed.
- **The review queue can contain non-transaction alerts.** The current version can save some unrecognized messages in local transaction notes, including messages containing verification codes. Review entries before confirming them and redact sensitive information before sharing screenshots, records, or CSV files.
- **Internal transfers leave your net balance unchanged.** When enabled, confirmed internal transfers appear as equal amounts in monthly income and expenses. Check that a TNG debit and a ShopeePay credit belong to the same transfer even when the amounts match.
- **CSV exports contain the bills currently selected by your filters.** Clear the filters before exporting to include all entries. A CSV is a copy of your bills and serves a different purpose from a full app backup.

### AI and privacy

Payment notifications are parsed using rules on your device and require no model API key. Manual entry and basic local text entry and queries work offline. Four home screen widgets show today's expenses, quick entry, seven-day expenses, and bills awaiting confirmation.

Use **Settings → AI Models & API Key** to configure Gemini, OpenAI, Claude, DeepSeek, or Ollama. You can enter a model ID, fetch the server's model list, set a custom base URL, and test image recognition with a generated receipt. API keys are stored on the device using Android Keystore-backed encryption. When you use AI for receipt scanning, splitting a bill, or querying your records, the selected service or gateway receives the relevant request data and uses your configured quota. Receipt scanning requires a model that accepts images.

To connect a phone to Ollama running on your computer, set the base URL to `http://<computer-LAN-IP>:11434` and allow the phone to reach the port over your trusted local network. A standard local Ollama setup can leave the API key blank.

### Local build

Use Android Studio or Gradle 9.3.1 with the project's Android SDK 36.1. Debug builds read `debug.keystore` from the project root. Keep your existing key for in-place updates of builds signed with that key.

~~~bash
gradle :app:assembleDebug :app:testDebugUnitTest
~~~

The APK is generated at `debug/build/outputs/apk/debug/app-debug.apk`. Local and instrumented test sources are in `debug/src/test/` and `debug/src/androidTest/`, respectively.

<a id="model-presets"></a>

## 模型预设 / Model presets

下表列出当前代码中的默认配置。实际可用模型取决于你的账号和服务商，可在应用内通过「读取服务端模型」核对。

These are the defaults in the current source. Model availability depends on your account and provider. Use the in-app model list to check what you can access.

| 服务商 / Provider | 默认模型 / Default model | 默认地址 / Default base URL |
| --- | --- | --- |
| Google Gemini | `gemini-3.8-flash` | `https://generativelanguage.googleapis.com` |
| OpenAI | `gpt-6-luna` | `https://api.openai.com` |
| Anthropic Claude | `claude-sonnet-5-5` | `https://api.anthropic.com` |
| DeepSeek | `deepseek-flash` | `https://api.deepseek.com` |
| Ollama | `qwen2.5vl` | `http://10.0.2.2:11434`（模拟器 / emulator） |
