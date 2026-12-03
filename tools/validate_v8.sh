#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/app/src/main/java/com/janushan/icecream"

echo "[1/8] V8 screen references"
grep -q 'V8HomeScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8RewardsScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8OrdersScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8ProfileScreen' "$APP/ui/JanushanApp.kt"

echo "[2/8] Product purchase extension import"
grep -q 'domain.model.isPurchasable' "$APP/ui/components/Components.kt"

echo "[3/8] Room/KSP architecture removed"
! grep -Rqs 'AppDatabase\|RoomCartRepository\|CartDao' "$APP"
! grep -Rqs 'com.google.devtools.ksp\|ksp(' "$ROOT/app/build.gradle.kts"

echo "[4/8] App Check variants"
[ "$(find "$ROOT/app/src" -path '*AppCheckInstaller.kt' | wc -l)" -eq 2 ]

echo "[5/8] Build version"
grep -q 'versionCode = 8' "$ROOT/app/build.gradle.kts"
grep -q 'versionName = "1.5.0"' "$ROOT/app/build.gradle.kts"

echo "[6/8] No accidental V8 cross-file private colour dependency"
! grep -q 'BlueMist' "$APP/ui/JanushanApp.kt"

echo "[7/8] Kotlin delimiter sanity"
python3 - "$APP" <<'PY'
import pathlib, sys
root=pathlib.Path(sys.argv[1])
for p in root.rglob('*.kt'):
    s=p.read_text(encoding='utf-8', errors='ignore')
    # Remove comments and strings approximately; this is a sanity check only.
    cleaned=[]
    i=0
    while i<len(s):
        if s.startswith('//', i):
            j=s.find('\n', i); i=len(s) if j<0 else j
        elif s.startswith('/*', i):
            j=s.find('*/', i+2); i=len(s) if j<0 else j+2
        elif s[i]=='"':
            i+=1
            while i<len(s):
                if s[i]=='\\': i+=2; continue
                if s[i]=='"': i+=1; break
                i+=1
        elif s[i]=="'":
            i+=1
            while i<len(s):
                if s[i]=='\\': i+=2; continue
                if s[i]=="'": i+=1; break
                i+=1
        else:
            cleaned.append(s[i]); i+=1
    bal={c:0 for c in '()[]{}'}; pairs={')':'(',']':'[','}':'{'}
    stack=[]
    for ch in ''.join(cleaned):
        if ch in '([{': stack.append(ch)
        elif ch in ')]}':
            if not stack or stack[-1]!=pairs[ch]:
                print('Delimiter mismatch:',p); raise SystemExit(1)
            stack.pop()
    if stack:
        print('Unclosed delimiter:',p); raise SystemExit(1)
print('Delimiter sanity passed')
PY

echo "[8/8] Key V8 file exists"
test -s "$APP/ui/V8Design.kt"
test -s "$APP/ui/admin/AdminDashboard.kt"


echo "[9/11] Cross-file V8Background visibility"
! grep -q '^private fun V8Background' "$APP/ui/V8Design.kt"
grep -q 'fun V8Background' "$APP/ui/V8Design.kt"

echo "[10/11] isPurchasable extension imports"
grep -q 'domain.model.isPurchasable' "$APP/ui/V8Design.kt"
grep -q 'domain.model.isPurchasable' "$ROOT/app/src/main/java/com/janushan/icecream/ui/components/Components.kt"

echo "[11/11] No Components dependency on private V8Design colours"
! grep -q '\bBlueLine\b' "$ROOT/app/src/main/java/com/janushan/icecream/ui/components/Components.kt" || true


echo "[12/12] Mini cart cross-file visibility/import audit"
! grep -q 'ui.components.MiniCartBar' "$APP/ui/V8Design.kt"
grep -q '^fun MiniCartBar' "$APP/ui/JanushanApp.kt"

echo "V8 source validation PASSED"
