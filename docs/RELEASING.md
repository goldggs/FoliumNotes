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

## Release v1.0.0: attempt record

- Tag `v1.0.0` pushed on `main` at `c36ed56` (all of Parts A to E merged; `main` CI run 52679000569 green).
- Release run `52680210877` failed in "Verify size, permissions, manifest, and signature". The tag check, version
  code check, and keystore secret check passed. Missing input: repository variable `RELEASE_CERT_SHA256`. Owner step:
  compute the SHA-256 of the release certificate from the keystore (`keytool -list -v -keystore foliumnotes-release.jks`,
  the SHA256 line, with colons removed or kept, since the workflow strips them) and set it as the repository variable.
- After that: re-run the failed release run (or delete and re-push the tag). The tag stays on `c36ed56` unless the
  owner asks otherwise. Then run the "Verifying a release" checks above and record the results here.
