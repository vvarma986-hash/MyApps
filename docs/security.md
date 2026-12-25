# Security status

## Implemented safeguards

- The Room database is configured with SQLCipher.
- A random 256-bit database passphrase is stored in encrypted preferences protected by an Android Keystore master key.
- Android backup of app data is disabled to avoid restoring an encrypted database without its device-bound key.
- The activity sets `FLAG_SECURE` to block screenshots and recent-app previews.
- No internet permission or analytics/advertising SDK is included.
- User-selected exports use password-based AES-GCM encryption and an integrity checksum; restore verifies the archive and database before replacing current data.
- Restore keeps a private copy of the previous encrypted database and its key before replacement.

## Important limitations

- There is no in-app PIN, biometric unlock, or inactivity lock.
- Backup/restore has not been tested end-to-end on a physical phone; verify round-trip recovery using dummy data first.
- The internal restore-safety copy has no user-facing recovery browser.
- Customer documents and jewellery photographs are not supported.
- Financial ledger integrity, migrations, multi-user access, and recovery have not received an independent security audit.
- This build was compiled, but it was not installed or tested on a physical Android device by the build environment.

Do not treat this prototype as a secure production financial system. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or someone with sufficient device-level access. Establish a tested external backup and recovery process before entering real records.
