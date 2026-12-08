# Contributing to Trow

Trow is an Android-only Chromium browser project. Contributions should keep the
engine reproducible, mobile-friendly, and secure.

## Before changing code

1. Read [ARCHITECTURE.md](docs/ARCHITECTURE.md), [UPDATING.md](docs/UPDATING.md),
   and [SECURITY.md](SECURITY.md).
2. Keep Chromium, Titanium, Vanadium, and helper-extension source versions
   pinned in `engine.lock`.
3. Avoid adding background services or telemetry unless there is a measured
   user benefit and a documented privacy impact.
4. Do not disable Chromium security features for performance measurements.

## Validation

Run:

```bash
bash scripts/validate-project.sh
```

For engine or patch changes, build both supported Android ABIs on a provisioned
Linux host and follow [TESTING.md](docs/TESTING.md). A successful static test
does not replace an APK build or device testing.

## Upstream changes

Prefer a minimal Trow overlay over copying large upstream source areas. Keep
third-party copyright and license notices intact, document the upstream commit,
and test patch application against the exact pinned source revision.
