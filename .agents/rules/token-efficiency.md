---
trigger: always_on
---

# Token Efficiency Rules

1. **Gradle Commands**: Always pass `--console=plain -q` on Gradle commands. Only add `--stacktrace` if a build fails.
2. **Targeted File Reading**: Never read whole files over 300 lines. Search first (`rg -n` / `grep -rn`) and read targeted line ranges.
3. **UI & Browser Delegation**: Delegate UI verification and DOM/console checks to the `/browser` subagent so screenshots do not bloat the main chat thread.
4. **Concise Output**: Keep responses ultra-concise and code-first, matching Caveman style.
5. **Build & Test Log Filtering**: When running builds or tests, pipe noisy output through `| tail -n 60` or write full logs to `/tmp/build.log` and inspect only the failing lines—never dump raw multi-hundred-line logs into context.
