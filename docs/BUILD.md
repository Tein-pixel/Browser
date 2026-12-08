# Building Trow

## Requirements

- Ubuntu 24.04 x86-64 is the reference build environment.
- Git, Python 3, Java tooling, and the Chromium `depot_tools` toolchain are
  installed/managed by the upstream build process.
- Recommended builder: 32 GB RAM and at least 200 GB free SSD space.
- Reliable internet access; the Chromium source and Android dependencies are
  large.
- Do not use the Redmi 9C or a low-memory laptop as the Chromium build host.
  Use the phone only for APK testing.

A GitHub-hosted runner can be selected in the workflow, but it may not have
enough free disk or memory for a full Chromium compilation. A self-hosted
Linux runner with ample SSD space is the recommended repeatable build setup.

## Local build

Create a persistent signing key and a text properties file. Keep both private.
Do not commit either file.

Example properties file:

```properties
keyAlias=trow
keyPassword=YOUR_KEY_PASSWORD
storePassword=YOUR_STORE_PASSWORD
```

Generate a keystore using `keytool`, then base64-encode the two files.

- `LOCAL_TEST_JKS`: base64 of the properties file above.
- `STORE_TEST_JKS`: base64 of the persistent JKS keystore.

On Linux, encode without line wraps:

```bash
base64 -w0 local.properties
base64 -w0 trow-release.jks
```

Export the resulting strings as environment variables, then run:

```bash
export LOCAL_TEST_JKS='...'
export STORE_TEST_JKS='...'
bash scripts/build-trow.sh
```

The first build downloads Chromium and Android dependencies and can take a long
time. Subsequent builds can reuse the generated source/build tree in
`.build/engine`.

## GitHub Actions build

1. Open **Settings → Secrets and variables → Actions** in this repository.
2. Add `LOCAL_TEST_JKS` and `STORE_TEST_JKS`.
3. Open **Actions → Trow Android Build → Run workflow**.
4. Select `ubuntu-latest` for a trial, or `self-hosted` when a Linux runner
   with sufficient resources is configured.
5. Download the `trow-apks` artifact from the completed workflow run.

The bundled helper extension is pinned to v0.0.1 and its SHA-256 digest is
checked during the build. To update it, change the version and digest in
engine.lock and rerun the extension test checklist. The pinned source commit
is recorded in the same file and linked from NOTICE.

The signing key must remain the same between updates. Changing it will prevent
Android from installing the new APK over an existing Trow installation.

## Output and verification

The build wrapper looks for the generated APKs under:

```text
.build/engine/chromium/src/out/release/
```

It verifies that the APK package name is `com.browser.trow` and that the
launcher label is `Trow`. It then prints SHA-256 checksums.

## Reproducibility

The engine source commit and Vanadium tag are recorded in `engine.lock`.
Do not update either pin independently. When changing the upstream revision,
verify that the selected Titanium commit's Vanadium submodule points to the
same Vanadium commit/tag recorded in the lock file.
