# Trow UI design and motion specification

**Status: design specification only. The current repository is an engine build wrapper and branding overlay; it does not yet contain a Trow-owned native browser UI implementation.** This document defines the visual and performance acceptance criteria for the next native-source patch. It is not evidence that the UI has already changed.

## Visual direction

Trow should feel calm, premium, and compact. Use a restrained dark/light palette, readable typography, consistent spacing, and soft translucent surfaces. Do not use a neon palette, oversized gradients, giant cards, excessive shadows, or a grid of square boxes.

- **Surfaces:** black/charcoal in dark mode and neutral light surfaces in light mode. Use a translucent tint with a subtle 1 dp edge highlight; keep text and icons high contrast.
- **Shape:** compact rounded controls, generally 12–18 dp corner radii. Use pill shapes only where the control semantics support them.
- **Hierarchy:** browser content remains the focus. Keep the address/search control, navigation, tab count, and primary actions compact and aligned.
- **Glass treatment:** reserve the liquid-glass effect for browser chrome surfaces such as the address area, toolbar, and tab sheet. Use a translucent surface and subtle edge highlight as the baseline; do not blur the web page or the whole screen.
- **No clutter:** avoid duplicate labels, decorative status chips, redundant cards, and permanent animation.

## Android-version and GPU policy

The app must not depend on Android 12 graphics APIs for core usability. Android's RenderEffect and blur support were added in API 31. Therefore:

- Android 10/11: use a translucent/tinted surface with alpha and a thin border. This still gives a glass-like appearance without requiring real-time backdrop blur.
- Android 12+: an optional low-radius blur may be evaluated on one fixed browser-chrome surface only. It must be disabled when profiling shows jank, high GPU cost, or excess battery use.
- Never run a large blur over a scrolling web page or animate blur radius continuously.
- Keep the page renderer independent from browser-chrome decoration so extension pages, popups, and web content remain unaffected.

Reference: [Android RenderEffect API](https://developer.android.com/reference/android/graphics/RenderEffect) and [Android custom drawing / graphics effects](https://developer.android.com/develop/ui/views/layout/custom-views/custom-drawing).

## Motion specification

Motion should make navigation understandable, not compete with page rendering.

- Typical transitions: 120–180 ms.
- Use alpha and small translation/scale changes; avoid animating layout width/height or triggering repeated measure/layout work.
- Use native Android animation primitives. Do not add a large animation dependency just for toolbar transitions.
- No infinite shimmer, pulsing, floating particles, animated gradients, or idle motion.
- Respect the system animator duration scale and provide a usable static state when animations are disabled.
- Tab-sheet open/close and toolbar state changes should be interruptible and should not block touch input.
- Reduced-motion behavior must be tested on Android 10 and newer.

## Performance acceptance

The glass surface and animation are accepted only when all of the following hold:

1. No repeated dropped frames during normal page scrolling, toolbar interaction, or tab switching on the low-memory test device.
2. The browser's web-content renderer receives no additional blur or custom drawing work from the Trow chrome surface.
3. No permanent background animation or service is required.
4. The static translucent fallback is visually legible and functional on Android 10/11.
5. System animations set to zero produce no stuck, invisible, or inaccessible control.
6. Extension toolbar icons, extension popups, keyboard focus, and touch targets remain usable.

Use a single translucent layer where possible. Avoid stacked translucent cards and unnecessary shadows because they add overdraw. Android's hardware-acceleration guidance recommends shallow rendering work and minimizing overdraw.

## Implementation boundary

The next UI implementation must be applied as a small, reviewable patch against the pinned Chromium/Titanium Android source. Keep the extension host, tab lifecycle, address-bar behavior, navigation, permissions, and accessibility behavior intact. The UI patch must have a matching regression test and a screenshot/test record before it is treated as complete.
