# Trow UI and motion specification

**Profile:** understated liquid glass; Chromium-native interactions; performance-first.
**Status:** the address/search-field tint/outline and supplied launcher artwork mapping are implemented in the build overlay; APK generation and device visual acceptance are still pending. This repository still does not contain a separate Trow-owned native browser UI or start page.

## Visual language

Trow should look calm and deliberate, not like a collection of square cards. Keep Chromium's native navigation, omnibox behavior, tab lifecycle, menus, and extension surfaces. Use rounded shapes only where they explain grouping or touch targets; avoid surrounding every control with a separate card.

### Address and search field

The initial Trow glass surface is intentionally small and local:

| Mode | Fill | Edge |
|---|---|---|
| Light | `#D9E9EFF7` (translucent pale cool surface) | 1dp theme outline |
| Dark | `#CC1C222B` (translucent deep slate) | 1dp theme outline |

The existing Chromium rounded omnibox shape and inner focused field shape are preserved. The tint shows a subtle layered surface without adding a new view hierarchy. Text, URL security state, clear button, voice/search actions, and extension/browser controls must remain legible and tappable.

This is not a backdrop-blur implementation. It uses alpha colour plus a thin outline, not RenderEffect, BlurMaskFilter, a translucent activity window, or a stack of glass panels. This keeps the same appearance path available to older Android releases and avoids making a costly blur effect part of every frame.

## Extension popup surfaces

Extension popups inherit the browser's preferred color scheme and use the same night-aware background color for their WebView and popup window. This removes the hardcoded white background that can flash before the first themed frame. The source patch is guarded and repeatable; the actual popup appearance still requires device testing with extensions that support dark mode.

## Motion

- Preserve Chromium's existing URL-focus, theme-colour, and toolbar-control transitions.
- Use motion to show state changes (focus, loading, opening/closing a panel), not as decoration.
- Do not add an always-running shimmer, animated gradient, rainbow border, blur pulse, or floating particle effect.
- Keep transition timing close to the existing native toolbar behavior; do not add a second animation layer on top of Chromium's own transitions.
- Respect the system's animation/accessibility settings when adding new transitions.

## Performance constraints

1. Keep the toolbar's view hierarchy and browser/extension lifecycle intact.
2. Do not add background services, continuous rendering loops, or large transparent overlays.
3. Avoid full-window translucency and large alpha-animated regions; limit the tinted glass surface to the omnibox.
4. Prefer a single rounded drawable and theme token over nested containers and bitmap effects.
5. Do not disable site isolation, sandboxing, certificate checks, or extension APIs to reduce memory.
6. Do not claim a performance improvement until frame pacing, PSS, battery, and thermal measurements have been recorded on a real device.

## Visual acceptance

The implementation is accepted only after the device test checklist passes in light mode, dark mode, and incognito mode. Check address editing, suggestion dropdown, security indicators, focus transitions, scrolling, one-handed touch targets, and accessibility font scaling. If the surface reduces contrast or causes visible jank, reduce its transparency or remove the outline before adding more effects.
