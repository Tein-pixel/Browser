# Trow UI design

The browser uses a restrained dark palette, compact controls, rounded surfaces, and a translucent address field. The layout prioritizes the page viewport.

- Background: near-black navy.
- Address bar: translucent blue-grey fill with a subtle outline and rounded capsule shape.
- Controls: compact touch targets with restrained pressed-state feedback.
- Motion: native view/ripple feedback only; no continuous shimmer, particle effects, or expensive blur.
- Accessibility: keep readable text contrast and test enlarged system fonts and keyboard resize.

The translucent address field is a lightweight alpha surface, not a true blurred backdrop. This is intentional for older Android devices.
