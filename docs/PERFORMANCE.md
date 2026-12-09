# Performance notes

Trow uses the Android System WebView already provided by the device, so this repository does not build or ship a separate Chromium engine. That removes the large Chromium source-build step but does not guarantee a smaller installed app or lower runtime memory on every device.

## Lightweight UI choices

- Native Android views for the toolbar and navigation dock.
- One active WebView; no background service or extra hidden browser engine.
- No telemetry, auto-sync, continuous shimmer, particles, or full-screen backdrop blur.
- Solid translucent surfaces with short outlines and rounded corners.

## Runtime variables

Runtime performance depends on the Android System WebView provider, page complexity, renderer processes, video codecs, network quality, active tabs, and installed scripts. Content scripts add parsing and JavaScript work on matching sites.

## Measurement plan

On the target Android 10 phone, record cold/warm startup, memory after 5 and 20 minutes, long-page scrolling, battery use, device temperature, and behavior with scripts disabled/enabled. Record the WebView provider and version with every result. No numeric speed, size, RAM, or battery claim should be published until measured on-device.
