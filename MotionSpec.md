# Motion & Haptics Spec (`v3.3.0.8.1.4`)

Single source of truth for new Compose animations and tactile feedback in `android-twa/`.

- Motion source: `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/motion/Motion.kt`
- Haptics source: `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/haptics/Haptics.kt`

## Spring & Tween Mapping

| Intent | Token | Spec |
| --- | --- | --- |
| Press / tap scale, crisp icon swap, reset | `Motion.springSnappy` | `damping = 0.7f`, `stiffness = 500f` |
| Enter, ring progress, collapsible sections, sway, tilt | `Motion.springGentle` | `damping = 0.85f`, `stiffness = 300f` |
| Celebrate (session complete, mascot hop) | `Motion.springBouncy` | `damping = 0.5f`, `stiffness = 400f` |
| Exit, crossfade, blink | `Motion.fast` | `120ms`, `FastOutSlowInEasing` |
| Standard fade / slide | `Motion.standard` | `220ms`, `FastOutSlowInEasing` |
| Emphasized transition | `Motion.emphasized` | `320ms`, `FastOutSlowInEasing` |
| Horizontal step / onboarding | `Motion.sharedAxisX()` | slide + fade (`standard` / `fast`) |
| Vertical reveal | `Motion.sharedAxisY()` | slide + fade (`standard` / `fast`) |
| Top-level / splash handoff | `Motion.fadeThrough()` | fade + subtle scale-in (`0.94f -> 1f`) |
| Button / mascot press scale | `Motion.pressScale` | `0.96f` |

## Spacing Scale

- `Motion.spaceHeaderBelowDp` = `8dp`
- `Motion.spaceCardGapDp` = `12dp`
- `Motion.spaceCardPaddingDp` = `16dp`
- `Motion.spaceSectionDp` = `24dp`

## Haptics Mapping

| Action | Call | Constant | API < 30 Fallback |
| --- | --- | --- | --- |
| Selection / minute tick / row tap | `Haptics.select(view)` | `CLOCK_TICK` | `CLOCK_TICK` |
| Confirm (Start/Pause/Continue/Save) | `Haptics.confirm(view)` | `CONFIRM` | `VIRTUAL_KEY` |
| Warn / error / reject | `Haptics.warn(view)` | `REJECT` | `LONG_PRESS` |
| Celebrate (session complete, onboarding done) | `Haptics.celebrate(view)` | `VIRTUAL_KEY_RELEASE` | `CLOCK_TICK` |

## Rules

1. Never use inline duration or spring literals in new `.8.1.4+` call sites — reference `Motion.*`.
2. Respect `LocalReducedMotion.current` for visual motion (snap/skip springs and infinite loops).
3. Gate decorative infinite animations on both `!reducedMotion` and `Lifecycle.State.RESUMED`.
4. Haptics remain independent of reduced-motion preference, respect `Settings.System.HAPTIC_FEEDBACK_ENABLED`, and fire only from UI-thread user interactions or discrete state transitions.
5. Prefer `Modifier.graphicsLayer { ... }` for animated scale/translation/alpha/rotation to stay on the GPU Draw/Layout phase at 120Hz.
