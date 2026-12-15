---
trigger: always_on
---

# UI Guardrails (Sprint A `v2.1.0+`)

1. **Navigation Cap (Max 5 Destinations)**:
   - `LockedInDestination` and `LockedInNavBar` / `LockedInLandscapeRail` must never exceed **5 primary destinations** (`Focus`, `Study`, `Notes`, `Rooms`, `Insights`).
   - All nav labels must use `maxLines = 1`, `softWrap = false`, and clean horizontal padding so labels never touch or clip on `360dp` compact phones or landscape rails.

2. **Overlay & Mascot Safe-Zones**:
   - No floating mascot or overlay may sit inside `YouTubePlayer` (dock the AI Study Robot inside the right-hand `AI Guide` panel/drawer instead).
   - No persistent floating mascot overlay may appear on `Rooms`, `Notes`, `Study`, or `Insights`, or within `80.dp` of bottom/end CTAs (`Join`, `Next Question`, `Start Focus`, or heatmap cells).

3. **Opaque Landscape Navigation Rail**:
   - `LockedInLandscapeRail` must use an opaque `MaterialTheme.colorScheme.surfaceContainer` background with `Modifier.clipToBounds()` so underlying screen text never bleeds through the rail.

4. **Gradle JDK Pinning**:
   - Always run Android Gradle builds and unit tests with:
     `JAVA_HOME=/data/user/0/ai.antigem/files/usr/lib/jvm/java-17-openjdk`
