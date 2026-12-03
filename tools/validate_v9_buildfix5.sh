#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/app/src/main"

fail(){ echo "FAIL: $1"; exit 1; }
pass(){ echo "PASS: $1"; }

# No illegal LocalContext.current calls remain inside click lambdas in V9Design.
if grep -nE 'onClick[[:space:]]*=[[:space:]]*\{[^}]*LocalContext\.current' "$APP/java/com/janushan/icecream/ui/V9Design.kt" >/dev/null; then
  fail "LocalContext.current is still used inside an onClick lambda"
fi
pass "No composable LocalContext call inside click lambdas"

grep -q 'val context = LocalContext.current' "$APP/java/com/janushan/icecream/ui/V9Design.kt" || fail "Home composable context capture missing"
pass "Home context is captured in composable scope"

for f in $(grep -RIl --include='*.kt' 'isPurchasable' "$APP/java"); do
  if [[ "$f" != *'/domain/model/Models.kt' ]] && ! grep -qE '(import com\.janushan\.icecream\.domain\.model\.\*|import com\.janushan\.icecream\.domain\.model\.isPurchasable)' "$f"; then
    fail "Missing isPurchasable import in $f"
  fi
done
pass "isPurchasable imports"

if grep -RIn --include='*.kt' -E 'AppDatabase|RoomCartRepository|androidx\.room|ksp\(' "$APP/java" "$ROOT/app/build.gradle.kts" >/dev/null; then
  fail "Room/KSP remnants detected"
fi
pass "Room/KSP removed"

count=$(find "$ROOT/app/src" -path '*/AppCheckInstaller.kt' | wc -l)
[[ "$count" -eq 2 ]] || fail "Expected exactly two AppCheckInstaller variants"
pass "App Check debug/release variants"

grep -q '<string name="app_name">JIC</string>' "$APP/res/values/strings.xml" || fail "Launcher label is not JIC"
pass "Launcher label JIC"

grep -q 'versionCode = 10' "$ROOT/app/build.gradle.kts" || fail "Version code not updated"
pass "Version 1.6.1/code 10"

python - "$ROOT" <<'PY'
from pathlib import Path
import re
import sys
root=Path(sys.argv[1])
files=list((root/'app/src/main/java').rglob('*.kt'))
for p in files:
    s=p.read_text()
    # Basic delimiter sanity after stripping strings/comments approximately.
    x=re.sub(r'"(?:\\.|[^"\\])*"','""',s,flags=re.S)
    x=re.sub(r'//.*','',x)
    x=re.sub(r'/\*.*?\*/','',x,flags=re.S)
    if any(x.count(a)!=x.count(b) for a,b in [('(',')'),('{','}'),('[',']')]):
        raise SystemExit(f'Delimiter mismatch in {p}')
print('PASS: Kotlin delimiter sanity')
PY

python - "$ROOT" <<'PY'
from PIL import Image
from pathlib import Path
import sys
root=Path(sys.argv[1])
p=root/'app/src/main/res/drawable-nodpi/ic_launcher_foreground.png'
im=Image.open(p).convert('RGBA')
b=im.getchannel('A').getbbox()
assert b, 'launcher foreground is empty'
left,top,right,bottom=b
assert left >= 50 and top >= 50 and im.width-right >= 50 and im.height-bottom >= 50, f'launcher artwork too close to edge: {b}'
print('PASS: full launcher logo has safe transparent margin')
PY

pass "V9 BuildFix5 validation complete"
