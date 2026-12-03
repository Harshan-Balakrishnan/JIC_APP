#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
fail=0
req=(
app/src/main/AndroidManifest.xml
app/build.gradle.kts
app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt
app/src/main/java/com/janushan/icecream/ui/V9Design.kt
app/src/main/java/com/janushan/icecream/ui/components/Components.kt
app/src/main/java/com/janushan/icecream/ui/components/MilkEffects.kt
app/src/main/res/drawable-nodpi/janu_peeking.png
app/src/main/res/drawable-nodpi/jic_logo_transparent.png
)
for f in "${req[@]}"; do [[ -f "$f" ]] || { echo "FAIL missing: $f"; fail=1; }; done
if grep -RIn 'RoyalBlueDeep' app/src/main app/src/debug app/src/release 2>/dev/null; then echo 'FAIL stale RoyalBlueDeep reference'; fail=1; fi
if ! grep -q '^import androidx\.compose\.ui\.text\.style\.TextAlign$' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'FAIL TextAlign import'; fail=1; fi
if ! grep -q '^import com\.janushan\.icecream\.R$' app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt; then echo 'FAIL R import'; fail=1; fi
if [[ -f app/src/main/java/com/janushan/icecream/AppCheckInstaller.kt ]]; then echo 'FAIL main AppCheckInstaller'; fail=1; fi
for f in app/src/debug/java/com/janushan/icecream/AppCheckInstaller.kt app/src/release/java/com/janushan/icecream/AppCheckInstaller.kt; do [[ -f "$f" ]] || { echo "FAIL missing $f"; fail=1; }; done
if grep -RInE '\b(AppDatabase|CartDao|RoomCartRepository)\b' app/src/main/java 2>/dev/null; then echo 'FAIL Room remnants'; fail=1; fi
if grep -nE 'com\.google\.devtools\.ksp|ksp\(' build.gradle.kts app/build.gradle.kts; then echo 'FAIL KSP remnants'; fail=1; fi
if ! grep -q '<string name="app_name">JIC</string>' app/src/main/res/values/strings.xml; then echo 'FAIL app label'; fail=1; fi
python3 - <<'PY'
from pathlib import Path
bad=[]
for p in Path('app/src/main/java').rglob('*.kt'):
    s=p.read_text(errors='ignore')
    if (s.count('{')!=s.count('}') or s.count('(')!=s.count(')') or s.count('[')!=s.count(']')):
        bad.append(str(p))
if bad:
    print('FAIL delimiter mismatch')
    print('\n'.join(bad))
    raise SystemExit(1)
print('PASS Kotlin delimiter sanity')
PY
if ((fail)); then echo 'V10 BuildFix7 validation FAILED'; exit 1; fi
echo 'V10 BuildFix7 validation PASSED'
