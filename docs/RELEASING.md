# Releasing

## Signing key

- One release keystore, used for every release forever. Losing it means existing installs can never
  update to a new build, because Android requires the same signer.
- The keystore and its passwords live only in GitHub Actions secrets. They are never committed.
- Keep an offline backup of the keystore file and both passwords (for example, an encrypted USB drive
  kept in two physical places). Test that the backup opens before you need it.

### Owner steps to add the key

1. Create the keystore on a trusted computer (do not do this inside the repository):

   ```
   keytool -genkeypair -v -keystore foliumnotes-release.jks -alias foliumnotes \
     -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Base64 encode it: `base64 -w 0 foliumnotes-release.jks > keystore.b64`
3. In GitHub, open Settings, then Secrets and variables, then Actions, and add:
   - `KEYSTORE_BASE64`: contents of `keystore.b64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`: `foliumnotes`
   - `KEY_PASSWORD`
4. Delete `keystore.b64` and keep the `.jks` file offline.
5. Record the signing certificate SHA-256 in `docs/RELEASING.md` (the app compares against it, spec 11).

## Signing dry run

Every pull request and push runs `signing-dry-run` in `ci.yml`. It creates a throwaway key inside the job, signs a
release build with it, verifies the signature, and deletes the key. It never publishes and never uses the release secrets.

## Cutting a release

1. Merge to `main` with CI green.
2. Tag the commit `vMAJOR.MINOR.PATCH` and push the tag.
3. `release.yml` builds, signs, checks the APK size, writes `version.json`, and creates the GitHub Release
   with exactly `FoliumNotes.apk` and `version.json`, plus the SBOM and mapping file.
4. The version code is derived from the tag (major * 10000 + minor * 100 + patch). The workflow fails if
   it does not increase compared with the previous release.

## Verifying a release

- `sha256sum FoliumNotes.apk` must equal `apkSha256` in `version.json`.
- `apksigner verify --print-certs FoliumNotes.apk` must show the expected certificate.

## Release v1.0.0 record

Released 2026-12-30 (UTC). Tag `v1.0.0` on `38dda39` (the `main` commit after PR #34, D161). Release run `52728425658`: success on all steps.

Attempts before the release (all failed at the verification step, nothing was published):

- `52680210877` on `c36ed56`: `RELEASE_CERT_SHA256` was empty. The owner then set it.
- `52724782101` on `d49b058`: the permission list passed (the `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` entry was already on the allow-list, now recorded in D161). The step failed because the certificate digest parser read an empty value: `apksigner` 37 prints `V2 Signer:` lines, not `Signer #1`. Fixed in PR #34 (D161).

The tag was moved to each new `main` commit, because the workflow and `check_apk.sh` come from the tagged commit. Nothing was published by the failed runs.

### Verification (outputs pasted)

1. SHA-256 of the APK matches `apkSha256` in `version.json`:

   ```
   $ sha256sum FoliumNotes.apk
   b160307896e79eab26e836b44b5602f161187ce5116fed52a7f1fd9304c41f2c  FoliumNotes.apk
   $ cat version.json
   {"versionCode": 10000, "versionName": "1.0.0", "apkSha256": "b160307896e79eab26e836b44b5602f161187ce5116fed52a7f1fd9304c41f2c", "minSdk": 29, "releasedAt": "2026-12-30T10:16:39Z"}
   ```

   Match.

2. Signing certificate. `RELEASE_CERT_SHA256` is compared inside release step 12 (run `52728425658`), after the value is normalized (colons and whitespace removed, lowercase hex). That step passed, and the APK's signer digest is:

   ```
   Verifies: true
   V2 scheme: true, V3 scheme: false
   Signer #1 certificate DN: CN=gold
   Signer #1 certificate SHA-256 digest: 46fbc1c3bbcedbe0be7df8116b2f1af4cdc323946dc358edd6fe4d96f81e7dd9
   ```

   This was printed with the `apksig` 9.5.3 library (the library behind `apksigner`), because the Android build-tools archive is not reachable from the sandbox. The CI `apksigner` step printed the same digest.

3. README link `https://github.com/ianthella/FoliumNotes/releases/latest/download/FoliumNotes.apk` returns HTTP 200, content type `application/vnd.android.package-archive`, 3,649,342 bytes. Its SHA-256 is `b160307896e79eab26e836b44b5602f161187ce5116fed52a7f1fd9304c41f2c`, the same as step 1.

4. Release assets (exactly these four): `FoliumNotes.apk` (3,649,342 bytes), `version.json` (192 bytes), `FoliumNotes.sbom.json` (907,624 bytes), `mapping.txt` (39,042,516 bytes). The release is not a draft or prerelease.

Owner: `RELEASE_CERT_SHA256` has to match the keystore's certificate. The owner should check the value against `keytool -list -v` on the keystore.
