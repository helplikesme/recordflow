# RecordFlow

**100% Offline** personal & wealth vault for Android (no `INTERNET` permission, `allowBackup="false"`, `FLAG_SECURE` screenshot protection, and Biometric Lock).

## Phase 1 Features
- **Biometric / PIN Lock:** Protects your financial & document vault on every launch.
- **Offline Bill & Document Scan:** Uses on-device ML Kit OCR to extract Merchant, Amount (₹), and Date from camera or gallery photos and saves images inside app-private storage.
- **Multi-Bank Accounts + CSV Import:** Track multiple bank accounts and import `.csv` statements offline.
- **Multi-Credit Cards:** Track credit limits, current spend, utilization %, and billing/due days.
- **Safe ZIP Backup:** Export all records and attached bill photos to a ZIP file anywhere via Storage Access Framework.

## How to Enable In-Place APK Updates (No Uninstall Needed!)
GitHub Actions runners generate a fresh debug key on every run, which is why debug APKs require uninstalling the previous version. To update RecordFlow **in place without losing data**:

1. Generate one keystore locally (only once):
   ```bash
   keytool -genkey -v -keystore recordflow-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias recordflow
   ```
2. Base64-encode `recordflow-release.jks` and add these 4 secrets in **GitHub Repo → Settings → Secrets and variables → Actions**:
   - `SIGNING_KEY_BASE64`
   - `KEY_ALIAS` (`recordflow`)
   - `KEY_STORE_PASSWORD`
   - `KEY_PASSWORD`
3. Every future GitHub Actions run will build **`RecordFlow-signed-apk`** signed with the exact same key, so updates install smoothly over the existing app!
