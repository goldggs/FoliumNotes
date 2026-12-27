# Threat model

Scope: FoliumNotes v1 as specified. Checked against the OWASP Mobile Top 10 and MASVS.
Status: first pass. It describes threats and the planned defense. Each defense is marked as
implemented or planned.

## Assets

- Notes, ink, and imported PDFs stored on the device.
- The bug report channel (public GitHub issues).
- The update channel (APK downloads from GitHub releases).

## Threats and defenses

| Area | Threat | Defense | State |
|---|---|---|---|
| Import (zip) | Zip slip via `..` or absolute paths | Reject such entries before any write | Planned, tests required |
| Import (zip) | Zip bomb | Per-entry and total size caps | Planned, tests required |
| Import (zip) | Malformed manifest | Validate before writing anything | Planned |
| Import (PDF) | Malformed or password-protected PDF | Clear error, no crash | Planned |
| Update | Tampered APK | SHA-256 against `version.json` | Planned |
| Update | Wrong signer | Compare signing certificate with installed app | Planned |
| Update | Downgrade | Reject `versionCode` not greater than installed | Planned |
| Network | Cleartext traffic | Cleartext denied in network security config | Implemented (config present) |
| Network | Unexpected hosts | Allow list of github.com, objects.githubusercontent.com, relay host | Implemented (config present) |
| Bug report | Leaking personal data | Diagnostics default off where personal; redaction before preview; user reviews preview | Planned |
| Bug report | Abuse of the relay | Validation, 32 KB cap, 5 per hour per hashed client | Implemented in relay code, not deployed |
| Bug report | Token exposure | Token is a Worker secret only; app holds no GitHub token | Implemented by design |
| Storage | Data read by other apps | `allowBackup=false`, app-private storage, no exported providers | Implemented |
| Logging | Content in logs | Single logging wrapper, release drops debug | Planned |
| Supply chain | Vulnerable dependency | OWASP Dependency-Check, pinned versions | Planned |
| Supply chain | Secrets in repo or APK | Keystore only in CI secrets, `.gitignore` covers keystores | Implemented |

## Out of scope for v1

Multi-user devices with a rooted or compromised OS, and physical attacks on an unlocked device.
