# Security policy

Trow is a browser project, so security reports should include enough detail to
reproduce the problem without exposing real user data.

## Reporting

For vulnerabilities in Trow-specific code, use GitHub's **Security → Advisories**
private reporting flow when it is enabled for this repository. Do not publish
unpatched vulnerabilities, exploit code, personal data, session cookies, or
private signing material in public issues.

For issues in the underlying Chromium, Vanadium, Titanium, or helper-extension
source, follow the responsible upstream project's security reporting process.
Trow's pinned revisions are listed in `engine.lock`.

## Release handling

- Track upstream Chromium/Titanium releases and review Vanadium security patches.
- Keep source revisions pinned; do not ship an unreviewed moving branch.
- Verify the downloaded helper extension against the SHA-256 digest in
  `engine.lock`.
- Do not weaken site isolation, sandboxing, certificate validation, or
  permission prompts to improve benchmark results.
- Test private browsing, permissions, extension installation, and downloads
  before release.

## Signing keys

Never commit JKS/keystore files, signing passwords, local.properties, or
base64-encoded signing secrets. Rotate a signing key only as a deliberate
release-management decision because Android will reject updates signed by a
different key.
