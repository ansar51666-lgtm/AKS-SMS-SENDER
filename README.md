# AKS SMS SENDER

Android Studio project for sending user-composed SMS messages to recipients who have explicitly opted in.

## Included
- Add/paste phone numbers (one per line, comma or semicolon separated); duplicates are removed.
- Message editor.
- Manual SIM picker: choose SIM 1 or SIM 2 for each run. The app does **not** automatically switch SIMs.
- Configurable per-run recipient limit from 1 to 85.
- Delay setting (minimum 30 seconds), Start, Stop and Clear.
- Progress, accepted/failed request counters and a local run report.
- SMS-style launcher icon, animated-looking mouse mascot label, and AKS contact footer (WhatsApp 03333997576).

## Important Android limitations
- The selected subscription ID is passed to Android's `SmsManager`. Actual dual-SIM behavior depends on the phone, Android build, carrier and active subscriptions. Test each SIM with your own number.
- A successful `sendTextMessage` call means Android accepted the send request; it does not prove delivery. This basic project does not implement delivery receipts.
- The app asks the user to confirm that recipients opted in. Do not use it for unsolicited messages, harassment, scams, or spam. Follow local laws and carrier rules. The maximum 85-recipient cap is a per-run safeguard, not a carrier allowance.
- Android/Google Play may restrict SMS permissions and distribution. This project is intended for local installation/testing; Play Store publication may require default-SMS-handler status or policy approval.

## Build in Android Studio
1. Extract this ZIP.
2. Open the `AKS-SMS-SENDER` folder in Android Studio.
3. Install Android SDK Platform 35 if prompted, then allow Gradle sync.
4. Connect a dual-SIM Android phone and run the `app` configuration.
5. Grant SMS and phone-state permissions. Verify the SIM picker and test with your own number before any real use.

## Publish to GitHub
This archive contains the complete project source. A GitHub repository has not been created or pushed automatically. Create an empty repository named `AKS-SMS-SENDER`, then upload these project files or run:

```bash
git init
git add .
git commit -m "Initial AKS SMS SENDER project"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/AKS-SMS-SENDER.git
git push -u origin main
```
