#!/usr/bin/env sh
# Read-only size estimate for a Termux backup. Optional argument: target directory.
set -eu
target="${1:-$HOME}"
# A cold cache over a large home (hundreds of thousands of files) can outlast the
# caller's own timeout, which would kill this helper mid-scan. Bound the walk and
# report what could not be measured instead of hanging or printing a partial sum.
budget="${TERMUX_ELITE_DU_TIMEOUT:-15}"
notes=

scan_kib() {
  dir=$1
  size=
  status=0
  if [ ! -d "$dir" ]; then
    printf unknown
    return 0
  fi
  if command -v timeout >/dev/null 2>&1; then
    size=$(timeout "$budget" du -sk "$dir" 2>/dev/null | awk '{print $1}') || status=$?
  else
    size=$(du -sk "$dir" 2>/dev/null | awk '{print $1}') || status=$?
  fi
  if [ "$status" -ne 0 ] || [ -z "$size" ]; then
    printf unknown
    return 1
  fi
  printf '%s' "$size"
}

home_kib=$(scan_kib "$HOME") || notes="home not measured: du exceeded ${budget}s; raise TERMUX_ELITE_DU_TIMEOUT or exclude caches"
prefix_kib=$(scan_kib "${PREFIX:-/nonexistent}") || notes="${notes:+$notes; }prefix not measured: du exceeded ${budget}s"

printf '%s\n' "home_kib: $home_kib"
printf '%s\n' "prefix_kib: $prefix_kib"
printf '%s\n' "target: $target"
# Toybox (Android) reports 512-byte blocks for -P; -k is KiB on toybox, busybox and GNU.
printf '%s\n' "target_free_mib: $(df -Pk "$target" 2>/dev/null | awk 'NR==2 {printf "%d", $4/1024}' || printf unknown)"
printf '%s\n' "target_writable: $([ -w "$target" ] && printf yes || printf no)"
printf '%s\n' "architecture: $(uname -m 2>/dev/null || printf unknown)"
printf '%s\n' "scan_budget_seconds: $budget"
if [ -n "$notes" ]; then printf '%s\n' "scan_note: $notes"; fi
exit 0
