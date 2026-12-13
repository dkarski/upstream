#!/usr/bin/env bash
# One entry point for the test profiles. Profiles are independent; run only what the change needs
# (see CONTRIBUTING.md).
#
#   scripts/test.sh unit [FILTER]   JVM rules: game, controller (model-based), navigation, catalog   (seconds)
#   scripts/test.sh integration     real files: PuzzleStore crash/recovery, E2E fixtures in sync      (seconds)
#   scripts/test.sh static          i18n, provenance of accepted assets, launcher and store icon      (< 2 s)
#   scripts/test.sh lint            Android lint                                                      (~15 s)
#   scripts/test.sh build           assembleDebug                                                     (seconds warm)
#   scripts/test.sh smoke           install the .test app, 6 short flows on the Kompakt (ux_smoke.py) (~2.5 min)
#   scripts/test.sh dev             unit + integration + static + build   (no device)
#   scripts/test.sh full            dev + lint + assembleRelease + smoke + shell smoke + UX scenarios ux_scenarios.py (slow, rare)
# FILTER: a Gradle --tests pattern, e.g. `scripts/test.sh unit '*GameController*'`.
# Each step prints its time; a failing step stops the run.
set -u
cd "$(dirname "$0")/.."
source scripts/env.sh

step() { # name command...
  local name=$1; shift
  local t0=$SECONDS
  echo "=== $name"
  if "$@"; then printf '    ok   %-26s %3ss\n' "$name" $((SECONDS - t0)) | tee -a "$TIMES"; else printf '    FAIL %-26s %3ss\n' "$name" $((SECONDS - t0)) | tee -a "$TIMES"; summary; exit 1; fi
}
summary() { echo; echo "--- timings"; cat "$TIMES"; echo "total ${SECONDS}s"; }
TIMES=$(mktemp)

gradle() { ./gradlew --console=plain -q "$@"; }
unit()        { step "unit" gradle :app:testDebugUnitTest --tests "${1:-dev.dkarski.upstream.game.*}" --tests "${1:-dev.dkarski.upstream.ui.*}"; }
integration() { step "integration" gradle :app:testDebugUnitTest --tests "dev.dkarski.upstream.data.*"; }
static() {
  step "i18n" python3 scripts/i18n_check.py --quiet
  step "provenance" python3 scripts/provenance_check.py
  step "launcher icon" python3 scripts/launcher_icon.py check
  step "store icon" python3 scripts/store_icon.py check
}
lint()  { step "lint" gradle :app:lintDebug; }
build() { step "assembleDebug" gradle :app:assembleDebug; }
device() {
  step "device present" bash -c 'adb get-state >/dev/null 2>&1 || { echo "no device: connect the Kompakt (adb devices)"; exit 1; }'
}
smoke() {
  device
  step "install .test" gradle :app:installDebug -PtestInstall
  step "ux_smoke" python3 scripts/ux_smoke.py
}

profile=${1:-}; shift || true
case "$profile" in
  unit)        unit "${1:-}" ;;
  integration) integration ;;
  static)      static ;;
  lint)        lint ;;
  build)       build ;;
  smoke)       smoke ;;
  dev)         unit; integration; static; build ;;
  full)        unit; integration; static; lint; build
               step "assembleRelease" gradle :app:assembleRelease
               smoke
               step "uitest shell smoke" python3 scripts/uitest.py smoke
               step "ux_scenarios (45 checks)" python3 scripts/ux_scenarios.py ;;
  *) sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
summary
