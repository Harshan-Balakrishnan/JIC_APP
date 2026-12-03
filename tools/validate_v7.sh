#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

echo "[1/5] JavaScript syntax"
node --check "$ROOT/functions/index.js"

echo "[2/5] Kotlin delimiter sanity"
python3 - "$ROOT" <<'PY'
from pathlib import Path
import sys
root = Path(sys.argv[1])
bad=[]
for p in (root/'app/src/main/java').rglob('*.kt'):
    s=p.read_text(errors='ignore')
    if s.count('{') != s.count('}') or s.count('(') != s.count(')') or s.count('[') != s.count(']'):
        bad.append(str(p))
if bad:
    raise SystemExit('Unbalanced Kotlin delimiters: ' + ', '.join(bad))
print('All Kotlin source delimiters are balanced.')
PY

echo "[3/5] Legacy Room/KSP removal"
if grep -RInE 'AppDatabase|CartDao|RoomCartRepository' "$ROOT/app/src"; then
  echo "Legacy Room source references detected."
  exit 1
fi
if grep -n 'ksp(' "$ROOT/app/build.gradle.kts"; then
  echo "KSP dependency/plugin detected."
  exit 1
fi

echo "[4/5] Variant App Check"
count=$(find "$ROOT/app/src" -name AppCheckInstaller.kt | wc -l | tr -d ' ')
[[ "$count" == "2" ]] || { echo "Expected exactly 2 AppCheckInstaller.kt files, found $count"; exit 1; }


echo "[5/5] Commerce hooks"
grep -q 'promotionId: String? = null' "$ROOT/app/src/main/java/com/janushan/icecream/domain/repository/Repositories.kt"
grep -q 'exports.adminGetBusinessAnalytics' "$ROOT/functions/index.js"
grep -q 'exports.unregisterAdminDevice' "$ROOT/functions/index.js"
grep -q 'override fun onNewToken' "$ROOT/app/src/main/java/com/janushan/icecream/core/notification/Notifications.kt"

echo "V7 static validation passed."
echo "Note: this does not replace Android Studio Gradle/lint/instrumentation/release-build verification."
