# GymStack Security, Privacy & Offline Authentication Boundaries

GymStack is an offline, local-first desktop application designed for single-device gym operations. Its encryption, file-access controls, and role-based permissions protect customer and business data on local storage while operating within the physical security boundaries of the host workstation.

## 1. Live Database & Backup Encryption (`v1.7.0`)

- **Authenticated SQLite page encryption:** Live workspace storage (`gym.db`) and Live backups under `backups/live/` (auto, manual, safety, and exported `.db` copies) use **SQLite3MultipleCiphers (`io.github.willena:sqlite-jdbc`)** configured with **ChaCha20-Poly1305** (`legacy = 0`, 4 KiB pages, per-page HMAC authentication). There is **no silent plaintext fallback** when opening an encrypted database without its key or wrong key.
- **Data Encryption Key (DEK) & Key Envelope (`live-key.enc`):**
  - Each encrypted Live workspace uses a freshly generated 256-bit random DEK and a formatted 160-bit Base32 **Recovery Key** stored wrapped with **AES-256-GCM** (256-bit key derived via 600,000-iteration PBKDF2-HMAC-SHA256) and Additional Authenticated Data (AAD) binding workspace identity and envelope format version.
  - **Windows (`DPAPI_WITH_RECOVERY`):** On Windows 10/11, the DEK is protected automatically using **Windows CurrentUser DPAPI** (`CryptProtectData` / `CryptUnprotectData`) alongside the offline Recovery Key. Switching to another Windows user account or another computer requires unlocking with the Recovery Key.
  - **macOS, Linux, or Windows Passphrase Mode (`PASSPHRASE_WITH_RECOVERY`):** Requires a user-chosen Workspace Passphrase (10+ characters) alongside the Recovery Key. Switching to passphrase mode **removes the automatic DPAPI slot** so local Windows accounts cannot silently unwrap `live-key.enc` without the passphrase or Recovery Key.
  - **Key rotation & portable backups:** Owners can rotate the 256-bit DEK and Recovery Key (`PRAGMA rekey` / staged encrypted vacuum + safety snapshot) from **Settings → Encryption & recovery…**. Exported Live backups include sibling `.sha256` and `.key.enc` files so they can be verified and restored on another machine using their Recovery Key or export passphrase.
- **No plaintext Live settings mirror:** Live workspace business settings (`gymName`, phone, email, tax ID, receipt configuration) are stored exclusively inside encrypted `gym.db` rather than mirroring plaintext `live-settings.properties` on disk. Pre-existing `live-settings.properties` and unencrypted `v1.6.0`/earlier databases are archived read-only under `backups/live/pre-encryption/` during upgrade.
- **Demo isolation:** The **Demo** workspace (`demo.db`, `demo-settings.properties`) remains frictionless and unencrypted with purely synthetic sample records, strictly isolated from Live data and cross-workspace backup restore.

## 2. File Permissions & SQLite Defense-in-Depth

- **OS owner-only permissions:** `WindowsDataProtection.restrictNtfsOwnerOnly` applies owner-only Windows NTFS DACLs (`AclFileAttributeView`) to Live database files, key envelopes, and backup vaults; macOS and Linux apply POSIX `0700` directory and `0600` file permissions.
- **SQLite engine hardening:** Database connections disable extension loading (`enableLoadExtension(false)`), set `PRAGMA trusted_schema = OFF`, `PRAGMA cell_size_check = ON`, bound expression/trigger depth via `SQLiteLimits`, and reject any database file containing SQLite `VIEW`, `TRIGGER`, or `VIRTUAL TABLE` (`FTS`/`RTree`) objects.

## 3. Staff Authentication & Operation-Level Authorization

The authentication and recovery flows in this section describe the current checkout. See the [v2.0.0 release notes](releases/v2.0.0.md) for the published package.

- **Live entry.** Unlock encrypted storage, then set up the first Owner or sign in with an existing staff account. Demo remains a separate workspace.
- **Password storage.** Staff passwords use PBKDF2-HMAC-SHA256 with 600,000 iterations, unique 16-byte salts, and constant-time comparison. New passwords require 12–256 characters.
- **Roles.** The Owner manages staff, full records, reports, data transfers, backups, and encryption. Front desk opens attendance, renewals, and trainer schedules. Trainer sees their linked schedule. Live data access checks the applicable permission. Staff management cannot disable the sole Owner.
- **Sessions.** Live sessions have a 30-minute idle limit and a 12-hour maximum lifetime. Lock, sign-out, workspace switch, and Live restore require fresh sign-in. Password changes invalidate other sessions using the old credential. An Owner reset revokes the affected staff sessions. Failed sign-in attempts persist across restarts and trigger bounded cooldowns.
- **Owner password recovery.** This offline code is displayed once and stored as a salted verifier. Recovery requires storage access, rate-limits failed attempts across restarts, replaces the code after use, revokes previous sessions, and records an audit event. A signed-in Owner must confirm their password to issue or replace a code. If both the password and code are unavailable, there is no password-reset fallback.
- **Database recovery.** The database Recovery Key unlocks encrypted storage through its matching envelope. It cannot reset a staff password. An in-place Live restore requires the current Owner and preserves current credentials and revocations. If Live cannot open, recovery into a separate encrypted copy preserves the original. An enrolled backup requires its source Owner credentials in addition to backup unlock authority.

## 4. Honest Limitations & Operating Boundaries

- **Historical unencrypted backups & SSD wear-leveling:** Upgrading from unencrypted GymStack builds (`v1.2.0`–`v1.6.0`) preserves a read-only copy of the pre-encryption database under `backups/live/pre-encryption/` and leaves prior user-exported backups untouched so nothing is silently destroyed. On modern SSDs and OS filesystems (APFS/NTFS/ext4), overwriting or deleting historical files does **not** guarantee cryptographic erasure of previously written flash blocks; enable OS full-disk encryption (BitLocker / FileVault / LUKS) from initial device provisioning when regulatory erasure guarantees are required.
- **Unlocked memory & front-desk session boundary:** While the Live workspace is unlocked and running, the active DEK resides in application memory (`zeroed` on workspace lock/exit). An attacker with administrator/root privileges or live process-memory access on an unlocked front-desk workstation can read in-memory data. Always lock Live (`Lock`) or lock the OS screen when stepping away.
- **Explicit document exports:** Printable PDF fee receipts, printable/HTML reports, and CSV spreadsheets intentionally produce human-readable files when exported through an authorized workflow. Treat exported files as confidential PII.
- **Browser demo scope:** The interactive web demo (`site/demo/`) runs completely client-side in your browser using `localStorage` with fictional sample data. This checkout offers Quick explore and simulated sign-in using the public sample accounts shown in the Demo. Browser roles demonstrate workflows only. Browser `localStorage` is **not** encrypted or suitable for real customer records.
- **Binaries & distribution status:** Windows binaries are currently unsigned (Microsoft SmartScreen prompt may appear) and macOS apps use ad-hoc signing without Apple notarization. Always verify `.sha256` checksums before running downloaded archives.
- **Certification scope:** GymStack does not claim independent formal third-party penetration testing, SOC 2, ISO 27001, or PCI-DSS certification.

## 5. Recommended Deployment Practices

1. **Back up the 160-bit Recovery Key offline** (printed or in a secure password manager) immediately when Live encryption is initialized or rotated. Without the Recovery Key, a reinstall, OS profile reset, or machine migration from DPAPI mode cannot recover `gym.db` or exported backups.
2. Run front-desk terminals under **standard (non-administrator) OS accounts** with automatic OS screen lock enabled alongside BitLocker / FileVault / LUKS full-disk encryption.
3. Keep exported CSV files, PDF receipts, and portable backup copies (`.db` + `.sha256` + `.key.enc`) on restricted, encrypted storage.
