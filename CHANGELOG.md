# RecordFlow — Engineering & Fix Log

## [Phase 1.1.0] - 2026-12-08
### Added & Upgraded (Based on Live Device Testing Feedback)
- **Smarter Bill OCR & Flexible Columns (`ReceiptTextParser` + Room v2 `MIGRATION_1_2`):**
  - Extracts **Sender / Merchant** (skipping invoice header noise), **Billed To / Customer Name**, prioritized **Final Total** (ignoring Sub Total), **Date**, and **bottom-of-bill details** (`Invoice No`, `GSTIN`, `Order ID`, `Policy No`, `Vehicle No`, etc.).
  - Added **Flexible Dynamic Custom Fields (`customFieldsJson`)** so each bill can store its own custom columns (auto-detected + user-editable).
- **Offline PDF Bill & Bank Statement Support (`pdfbox-android` + `PdfStatementParser`):**
  - Added **PDF** import button right inside **Add Bill** for accurate text extraction from digital/PDF bills.
  - Added **Import PDF / CSV** for Bank Accounts + Quick Bank Chips (`HDFC`, `SBI`, `ICICI`, `Axis`, `Canara`, `Kotak`) for fast 2-tap account setup.
- **Credit Card Camera/Gallery Scan (`CardTextParser`):**
  - Added **Scan Card** in Add Credit Card — extracts only the **last 4 digits**, **expiry**, and **issuer/network** offline (never stores full card number or CVV).
- **Unit Tests:** Added `PdfStatementParserTest`, `CardTextParserTest`, and expanded `ReceiptTextParserTest`.
- **R8 Release ProGuard Fix:** Added `-dontwarn` rules in `app/proguard-rules.pro` for optional `pdfbox-android` references (`com.gemalto.jp2.**`, `org.bouncycastle.**`) so signed `assembleRelease` builds cleanly.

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
- **`CsvStatementParser` Column Detection (`c63ffb1`, follow-up):** Fixed two column-matching bugs: (1) `"Dr/Cr"` matching `"dr"`/`"cr"` substrings, and (2) `"Description"` matching `"cr"` (`des-cr-iption`). Now `findCol` uses exact match then word-boundary (`\b`) matching and excludes already-assigned columns (`dateCol`, `descCol`, `typeCol`, `amountCol`, `balanceCol`).
- **CI Test Visibility (`c63ffb1`):** Enabled `testLogging` (`passed`, `skipped`, `failed`) in `app/build.gradle.kts` for clearer GitHub Actions test diagnostics.
