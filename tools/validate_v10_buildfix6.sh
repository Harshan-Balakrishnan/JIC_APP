#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

fail=0
check() {
  if "$@"; then :; else fail=1; fi
}

# Required files/resources
for f in \
  app/src/main/AndroidManifest.xml \
  app/build.gradle.kts \
  app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt \
  app/src/main/java/com/janushan/icecream/ui/V9Design.kt \
  app/src/main/java/com/janushan/icecream/ui/components/Components.kt \
  app/src/main/res/drawable-nodpi/janu_peeking.png \
  app/src/main/res/drawable-nodpi/jic_logo_transparent.png; do
  if [[ ! -f "$f" ]]; then echo "FAIL missing: $f"; fail=1; fi
done

# Exact screenshot root causes
if ! grep -q '^import com\.janushan\.icecream\.R$' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'FAIL missing R import'; fail=1; fi
if ! grep -q '^import androidx\.compose\.ui\.text\.style\.TextAlign$' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'FAIL missing TextAlign import'; fail=1; fi
if grep -qE '\bV10(Cream|Ink)\b' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'FAIL JanushanApp still depends on V9Design private V10 colors'; fail=1; fi
if ! grep -q 'R\.drawable\.janu_peeking' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'WARN janu_peeking no longer referenced from JanushanApp'; fi

# Previous compile-fix regressions
if ! grep -q '^import androidx\.compose\.animation\.core\.animateFloat$' app/src/main/java/com/janushan/icecream/ui/V9Design.kt; then echo 'FAIL missing animateFloat import'; fail=1; fi
if [[ -f app/src/main/java/com/janushan/icecream/AppCheckInstaller.kt ]]; then echo 'FAIL main AppCheckInstaller redeclaration risk'; fail=1; fi
for f in app/src/debug/java/com/janushan/icecream/AppCheckInstaller.kt app/src/release/java/com/janushan/icecream/AppCheckInstaller.kt; do
  [[ -f "$f" ]] || { echo "FAIL missing AppCheck variant: $f"; fail=1; }
done

if grep -RInE '\b(AppDatabase|CartDao|RoomCartRepository)\b' app/src/main/java >/tmp/jic_stale.txt; then cat /tmp/jic_stale.txt; echo 'FAIL stale Room architecture reference'; fail=1; fi
if grep -nE 'com\.google\.devtools\.ksp|ksp\(' build.gradle.kts app/build.gradle.kts >/tmp/jic_ksp.txt; then cat /tmp/jic_ksp.txt; echo 'FAIL stale KSP reference'; fail=1; fi

# Launcher identity
if ! grep -q '<string name="app_name">JIC</string>' app/src/main/res/values/strings.xml; then echo 'FAIL launcher label is not JIC'; fail=1; fi

# Simple Kotlin syntax sanity through compiler front-end. Dependencies are intentionally omitted, so only syntax-like failures are checked.
find app/src/main/java -name '*.kt' -print0 | xargs -0 /root/.sdkman/candidates/kotlin/current/bin/kotlinc -Xskip-prerelease-check -d /tmp/jic_v10_syntax.jar 2>&1 >/tmp/jic_v10_kotlinc.txt || true
if grep -Eq 'expecting |unexpected tokens|redeclaration:|conflicting overloads' /tmp/jic_v10_kotlinc.txt; then
  echo 'FAIL Kotlin syntax-like diagnostics detected:'
  grep -E 'expecting |unexpected tokens|redeclaration:|conflicting overloads' /tmp/jic_v10_kotlinc.txt | head -80
  fail=1
else
  echo 'PASS Kotlin syntax-like front-end check (no parser/redeclaration diagnostics)'
fi

# Archive integrity will be checked after packaging.
if [[ "$fail" -ne 0 ]]; then
  echo 'V10 BuildFix6 validation FAILED'
  exit 1
fi
echo 'V10 BuildFix6 validation PASSED'
