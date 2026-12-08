# Security policy

Trow is a browser that executes web content. Treat imported scripts and extension packages as untrusted code.

## Reporting

For Trow-specific vulnerabilities, use GitHub's **Security → Advisories** private reporting flow when it is enabled for this repository. Do not publish session cookies, personal data, private signing material, or unpatched vulnerabilities in public issues.

For vulnerabilities in Android System WebView, AndroidX WebKit, or other third-party dependencies, follow the responsible upstream project's security reporting process.

## Extension import model

- Imported userscripts and ZIP/CRX content scripts execute with access to the matched page's DOM and page JavaScript context.
- Trow asks for explicit user approval before installing imported code.
- Trow does not expose an unrestricted JavaScript-to-native bridge to arbitrary websites.
- Imported content scripts receive no Chrome extension APIs, Android permissions, or extension host permission grants.
- The current CRX importer extracts a ZIP payload but does not cryptographically verify the CRX publisher signature. Treat CRX files like unverified archives and import only from sources you trust.
- ZIP/CRX extraction is size-limited and rejects unsafe relative paths.

## Browser security

- Keep local file and content access disabled for web pages.
- Keep mixed content blocked.
- Keep Safe Browsing enabled where provided by the Android WebView implementation.
- Do not ignore certificate errors or weaken platform TLS validation.
- Do not add broad native bridges to make extension APIs appear compatible.

## Dependency and release handling

Review AndroidX, Android Gradle Plugin, Kotlin, Gradle, and system WebView provider updates. Keep dependencies pinned to reviewed versions and rerun the build and device test checklist before releases.

Never commit JKS/keystore files, signing passwords, local.properties, or base64-encoded signing secrets.
