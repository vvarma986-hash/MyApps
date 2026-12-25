# Security status

## Implemented safeguards

- The Room database is configured with SQLCipher.
- A random 256-bit database passphrase is stored in encrypted preferences protected by an Android Keystore master key.
- Android backup of app data is disabled to avoid restoring an encrypted database without its device-bound key.
- The activity sets `FLAG_SECURE` to block screenshots and recent-app previews.
- A six-digit PIN is required; PINs are salted and derived with PBKDF2-HMAC-SHA256 before storage in encrypted preferences.
- Optional strong biometric unlock is available on supported devices. The app locks after five minutes without activity and applies a 30-second delay after five incorrect PIN attempts.
- Forgotten-PIN reset requires authentication with the Android device credential or an available strong biometric; it does not delete database records.
- No internet permission or analytics/advertising SDK is included.
- User-selected exports use password-based AES-GCM encryption and an integrity checksum; restore verifies the archive and database before replacing current data.
- Restore keeps a private copy of the previous encrypted database and its key before replacement.
- Customer and pledged-jewellery photos/PDFs are stored as database BLOBs inside SQLCipher. Database backups therefore include attachments under the backup's AES-GCM encryption.
- Daily confirmed pure-metal rates, rate history, and risk/eligibility settings are stored in the encrypted database; historical item purity and original market valuation snapshots are preserved during schema migration.
- Loan reminders are local notifications with generic lock-screen text; customer messaging requires recorded consent and opens a draft for manual review/send.
- Business name, color palette, and SMS/WhatsApp reminder templates are stored in the encrypted local database. Reminder templates support customer and store-name placeholders; the app does not send messages automatically.
- Android biometric authentication is only an optional local app-unlock mechanism. The app does not capture or store customer fingerprints or use a phone fingerprint sensor to identify a borrower.

## Important limitations

- Backup/restore has not been tested end-to-end on a physical phone; verify round-trip recovery using dummy data first.
- The internal restore-safety copy has no user-facing recovery browser.
- Reminder delivery, photo/document picker behavior, PDF previews, and attachment backup/restore have not been verified on a physical phone.
- Messaging history records that a handoff was prepared; it cannot prove the message was sent or received.
- Financial ledger integrity, migrations, multi-user access, and recovery have not received an independent security audit.
- The version 6-to-7 migration test compiles, but has not been executed in this verification because no emulator or device is connected. No independent security review has been completed.

Do not treat this prototype as a secure production financial system. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or someone with sufficient device-level access. Establish a tested external backup and recovery process before entering real records.
