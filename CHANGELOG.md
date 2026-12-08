# RecordFlow — Engineering & Fix Log

## [Phase 1.0.0] - 2026-12-08
### Added (Core Features & Security)
- **100% Offline Architecture:** Removed `INTERNET` permission from `AndroidManifest.xml`; set `android:allowBackup="false"`.
- **Screen & Access Security:** Enabled `FLAG_SECURE` in `MainActivity` (blocks screenshots and Recents previews) + `BiometricHelper` (Fingerprint / Face / PIN lock).
- **Private Vault Storage:** Bill images copied into app-private `filesDir/bills/` sandbox; `FileProvider` restricted to `bills/` and `scans/`.
- **Offline OCR Bill Scanner:** Added ML Kit On-Device Text Recognition + `ReceiptTextParser` to extract Merchant, Total Amount (₹), and Date without internet.
- **Multi-Bank Accounts & CSV Import:** Added `BankAccountEntity`, `BankTransactionEntity`, and `CsvStatementParser` supporting both `Debit/Credit` and `Amount + Dr/Cr` CSV formats.
- **Multi-Credit Cards & Safe ZIP Backup:** Added `CreditCardEntity` (limit, spend, billing/due days) and SAF-based `exportBackupZip`.
- **Consistent APK Signing Setup:** Configured `signingConfigs.release` in `app/build.gradle.kts` + GitHub Actions workflow (`build.yml`) to support seamless in-place APK updates via GitHub Secrets.

### Fixed
- **`CsvStatementParser` `Dr/Cr` Column Collision (`c63ffb1`):** Fixed a bug where a `"Dr/Cr"` type column matched `"dr"` and `"cr"` substrings for separate `Debit`/`Credit` amount columns. Now `typeCol` is resolved first and excluded from `debitCol`/`creditCol` matching.
- **CI Test Visibility (`c63ffb1`):** Enabled `testLogging` (`passed`, `skipped`, `failed`) in `app/build.gradle.kts` for clearer GitHub Actions test diagnostics.
