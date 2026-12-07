---
name: jee-product-architect
description: Competitive UX deconstruction, WCAG AA theme design, 120Hz Compose physics, and zero-cost JEE study blueprints for LOCKED-IN Study.
---

# JEE Product Architect

Use this skill when designing or auditing student-facing study workflows, UI layouts, themes, or 120Hz Jetpack Compose interactions in `locked-in-study`.

## Core Principles

1. **Competitive UX Deconstruction**:
   - **GoodNotes / Apple Notes**: Low-latency dot-grid canvas, rubber-band shape previews, 4-corner resize handles, and offline PDF/DPP import & A4 export.
   - **Regain / Forest**: Unbreakable Strict-Mode countdowns with monotonic `SystemClock.elapsedRealtime()` deadlines, surgical Shorts/Reels blocking that fails open on ambiguous lecture views, and clear commitment summaries.
   - **YPT (Yeolpumta)**: 24-hour 10-minute (144-bucket) activity timeline bars, subject-color heatmaps, and separated Study vs. Power-Break tracking.
   - **Study Discord**: Low-friction 2-person / small-group rooms with live activity badges and zero-clutter audio/whiteboard collaboration.

2. **WCAG AA Theme Design**:
   - Ensure >= 4.5:1 contrast for body text and >= 3:1 for large text/icons across all curated themes (**Obsidian Tactical**, **E-Ink Paper / Daylight**, **Nordic Slate**, **Amber Terminal (2 AM)**).
   - Provide stable subject color + shape indicators so colorblind users can distinguish subjects on timelines and heatmaps.

3. **120Hz Compose Physics**:
   - Defer continuously changing state to `Modifier.graphicsLayer { ... }` and `Modifier.offset { ... }`.
   - Use damped spring physics (`dampingRatio = 0.72f–0.78f`) for dock scrubbing, card flips, and sheet transitions.
   - Drive multi-pane Study-Deck layouts from adaptive window-width breakpoints (`< 360dp`, `360dp–411dp`, `412dp–719dp`, `>= 720dp`).

4. **Zero-Cost JEE Study Blueprints**:
   - Keep all core timers, SM-2 revision decks, mistake-to-repair loops, lecture checkpoints, and CBT 180-minute mocks 100% offline with `$0` server cost.
