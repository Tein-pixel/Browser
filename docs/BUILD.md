# Building Trow

## Requirements

- Ubuntu 24.04 x86-64 is the reference build environment.
- Git, Python 3, Java tooling, and the Chromium `depot_tools` toolchain are
  installed/managed by the upstream build process.
- Chromium's Android build guide lists 8 GB RAM as a minimum, recommends more
  than 16 GB, and requires at least 100 GB of free disk space. Trow recommends
  32 GB RAM and 200 GB free SSD space for a less constrained build.
- Reliable internet access; the Chromium source and Android dependencies are
  large. Android Chromium builds are supported on Linux, not Windows or macOS.
- See the [official Chromium Android build requirements](https://chromium.googlesource.com/chromium/src/+/main/docs/android_build_instructions.md).
- Do not use the Redmi 9C or a low-memory laptop as the Chromium build host.
  Use the phone only for APK testing.

The standard GitHub-hosted Linux runner for a public repository has 14 GB of
SSD storage. That is not enough for Chromium's documented 100 GB free-space
minimum, so it is intentionally not the default for the full build. A
configured larger runner or a self-hosted Linux x86-64 machine is required. See
[GitHub-hosted runner specifications](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)
and the [Chromium Android build requirements](https://chromium.googlesource.com/chromium/src/+/main/docs/android_build_instructions.md).

For a repeatable local build, Trow recommends 32 GB RAM and 200 GB free SSD
space. The script's default preflight minimum remains 8 GiB RAM and 100 GiB
free space, matching Chromium's published floor.

## Build model

This is a Chromium source build, not an Android Studio Gradle import. The wrapper invokes the upstream Chromium GN/Ninja build, which compiles the browser engine and Android APKs.

## Local build

Create a persistent signing key and a text properties file. Keep both private.
Do not commit either file.

Example properties file:

```properties
keyAlias=trow
keyPassword=YOUR_KEY_PASSWORD
storePassword=YOUR_STORE_PASSWORD
```

Generate a persistent keystore using `keytool`, then base64-encode the two files.
For example:

```bash
keytool -genkeypair -v -keystore trow-release.jks -storetype JKS \\
  -keyalg RSA -keysize 4096 -validity 10000 -alias trow
```

Use the same passwords in `local.properties` that you entered in `keytool`.

- `LOCAL_TEST_JKS`: base64 of the properties file above.
- `STORE_TEST_JKS`: base64 of the persistent JKS keystore.

The wrapper validates both base64 values before cloning Chromium. It uses a
restrictive file-creation mask and removes the decoded
`.build/engine/keys/local.properties` and `.build/engine/keys/test.jks`
after the build exits, including handled failures and interruptions. A forced
runner shutdown or host power loss cannot run shell cleanup, so use an isolated
or disposable build runner and check that the keys directory is empty before
reusing a machine.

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
3. Register or configure a Linux x86-64 runner with the required RAM and SSD,
   then add it to this repository or your organization.
4. Open **Actions → Trow Android Build → Run workflow**. The workflow only
   accepts runners carrying the `self-hosted`, `linux`, and `x64` labels.
5. Download the `trow-android-artifacts` artifact from the completed workflow run; it contains the signed ARM64 APK, App Bundle, and SHA-256 manifest.

The ARM64 GN configuration enables Control Flow Integrity and cast checks. The source regression test validates the requested GN flags, but successful GN generation and inspection of generated compiler flags remain release gates.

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

It verifies that the ARM64 APK is non-empty, has package name
`com.browser.trow`, launcher label `Trow`, the pinned engine version,
minimum Android API no higher than 29 (Android 10), and `arm64-v8a` native
code. It verifies the APK signature with Android
`apksigner` and the ARM64 App Bundle signature with `jarsigner` before
printing SHA-256 checksums. A successful compile without these checks is not
considered a successful Trow build.

## Reproducibility

The engine source commit and Vanadium tag are recorded in `engine.lock`.
Do not update either pin independently. When changing the upstream revision,
verify that the selected Titanium commit's Vanadium submodule points to the
same Vanadium commit/tag recorded in the lock file.
