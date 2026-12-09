# Security policy

Trow is an Android WebView browser. Reports should include enough detail to reproduce a problem without exposing real user data.

## Reporting

For vulnerabilities in Trow-specific code, use GitHub's Security → Advisories private reporting flow when it is enabled for this repository. Do not publish unpatched vulnerabilities, personal data, session cookies, private signing material, or malicious test packages in public issues.

For issues in Android System WebView or AndroidX WebKit, report them to the responsible upstream project. Trow does not bundle its own Chromium engine; security updates to the rendering engine are delivered through the device's WebView provider.

## Important extension limitations

- Trow is not a full Chrome extension host.
- Imported userscripts and content scripts execute in the page JavaScript context on matching HTTP/HTTPS sites.
- A script can read and modify page content and may interact with information visible to the website. Only import code from sources you trust.
- The current CRX importer extracts the ZIP payload but does not verify the CRX publisher signature.
- Background workers, extension popups, most chrome.* APIs, and Chrome Web Store installation are not supported.
- Do not treat a successful ZIP/CRX import as proof that the code is safe.

## Security defaults

Trow disables WebView file access and content URI access, blocks mixed content, cancels TLS certificate errors, blocks non-HTTP(S) top-level navigation, denies WebView permission requests by default, and does not expose a JavaScript-to-native bridge.

Do not weaken these controls to make a site or extension work. Any new native capability bridge must be designed with strict origin allowlists and reviewed separately.

## Signing keys

Never commit JKS/keystore files, signing passwords, local.properties, or base64-encoded signing secrets. The GitHub Actions debug build uses Gradle's temporary debug signing key. A production release key must be stored only in GitHub Actions Secrets.
