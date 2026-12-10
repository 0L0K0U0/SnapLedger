# SnapLedger

[简体中文](README.md) · **English**

## Overview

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

### Model presets

These are the defaults in the current source. Model availability depends on your account and provider. Use the in-app model list to check what you can access.

| Provider | Default model | Default base URL |
| --- | --- | --- |
| Google Gemini | `gemini-3.8-flash` | `https://generativelanguage.googleapis.com` |
| OpenAI | `gpt-6-luna` | `https://api.openai.com` |
| Anthropic Claude | `claude-sonnet-5-5` | `https://api.anthropic.com` |
| DeepSeek | `deepseek-flash` | `https://api.deepseek.com` |
| Ollama | `qwen2.5vl` | `http://10.0.2.2:11434` (emulator) |
