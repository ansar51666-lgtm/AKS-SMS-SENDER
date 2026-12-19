# AKS SMS SENDER

Android app for individually messaging recipients who have explicitly opted in.

Features:
- Enter recipients one per line, comma, or semicolon
- Compose an SMS
- Manually select SIM 1 or SIM 2 when Android exposes both
- Set a delay and a maximum batch size (capped at 50 per run)
- Start/stop and view processed/sent/failed counters
- No automatic SIM switching

Build: Open in Android Studio and build the app debug APK, or push to `main` / run the included GitHub Actions workflow.

Permissions: SEND_SMS and READ_PHONE_STATE. Device and carrier restrictions apply.

Responsible use: Only message people who consented. Respect opt-outs, local law, and carrier rules. This app does not bypass carrier limits.
