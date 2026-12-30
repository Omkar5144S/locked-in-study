# Android Device Verification Matrix

Active verification targets for LOCKED-IN Study (`v3.6.6+`):

| Device | Chipset Class | RAM Floor | Ink Frame Budget (300+ strokes + ghosts) | Required Smoke Tests |
| :--- | :--- | :--- | :--- | :--- |
| **iQOO 15** | Flagship 120Hz | 12 GB | `< 8 ms` | R8 toolbar smoke test, VoiceOverInk `AudioRecord` PCM, Focus parked thoughts |
| **Vivo Y33s** | MediaTek Helio G80 | 8 GB | `< 16 ms` | R8 toolbar smoke test, landscape toggle, VoiceOverInk `AudioRecord` PCM, Focus parked thoughts |
| **Realme 15X** | MediaTek Dimensity (mid-range) | `< 6 GB` (perf floor) | `< 20 ms` | R8 toolbar smoke test, DPR capped to `2.0`, R*-Tree throttled `<= 10 Hz`, 250 ms cold-start idle gate, 300+ strokes + ghost overlays |

## Mid-Range MediaTek/Dimensity Mitigations (v3.6.6 G1)
- Ink canvas backing-store `ImageBitmap` DPR capped to `2.0f` on devices reporting `< 6 GB` RAM (`PerformanceMode.effectiveCanvasDpr`).
- Spatial Memory R*-Tree queries throttled to max `10 Hz` (`100 ms` min interval) during continuous pan/zoom on low-RAM / Dimensity devices (`GhostOverlayController`).
- Non-critical Room roll-ups (folder summaries, background search index) deferred behind a `250 ms` idle gate on cold start (`NotebookViewModel.loadNotebooksState`).
- Zero `RenderEffect.createBlurEffect` and zero per-frame procedural noise.
