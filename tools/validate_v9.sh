#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/app/src/main/java/com/janushan/icecream"

printf '%s\n' '[1/10] V9 screen wiring'
grep -q 'V8HomeScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8RewardsScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8OrdersScreen' "$APP/ui/JanushanApp.kt"
grep -q 'V8ProfileScreen' "$APP/ui/JanushanApp.kt"
grep -q 'onOrder: (String) -> Unit' "$APP/ui/V9Design.kt"

echo '[2/10] Product purchase extension imports'
grep -q 'domain.model.isPurchasable' "$APP/ui/components/Components.kt"
grep -q 'domain.model.isPurchasable' "$APP/ui/V9Design.kt"

echo '[3/10] Room/KSP removed'
! grep -Rqs 'AppDatabase\|RoomCartRepository\|CartDao' "$APP"
! grep -Rqs 'com.google.devtools.ksp\|ksp(' "$ROOT/app/build.gradle.kts"

echo '[4/10] App Check variants'
[ "$(find "$ROOT/app/src" -path '*AppCheckInstaller.kt' | wc -l)" -eq 2 ]

echo '[5/10] JIC launcher label'
grep -q '<string name="app_name">JIC</string>' "$ROOT/app/src/main/res/values/strings.xml"
grep -q '<string name="app_name">JIC</string>' "$ROOT/app/src/main/res/values-ta/strings.xml"
grep -q '<string name="app_name">JIC</string>' "$ROOT/app/src/main/res/values-si/strings.xml"

echo '[6/10] V9 build version'
grep -q 'versionCode = 9' "$ROOT/app/build.gradle.kts"
grep -q 'versionName = "1.6.0"' "$ROOT/app/build.gradle.kts"

echo '[7/10] Launcher assets'
test -s "$ROOT/app/src/main/res/drawable-nodpi/ic_launcher_foreground.png"
test -s "$ROOT/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
test -s "$ROOT/app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png"
grep -q '@drawable/ic_launcher_foreground_layer' "$ROOT/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"

echo '[8/10] Kotlin delimiter sanity'
python3 - "$APP" <<'PY'
import pathlib, sys
root=pathlib.Path(sys.argv[1])
for p in root.rglob('*.kt'):
    s=p.read_text(encoding='utf-8', errors='ignore')
    stack=[]; pairs={')':'(',']':'[','}':'{'}
    i=0
    while i < len(s):
        if s.startswith('//', i):
            j=s.find('\n', i); i=len(s) if j<0 else j+1; continue
        if s.startswith('/*', i):
            j=s.find('*/', i+2); i=len(s) if j<0 else j+2; continue
        ch=s[i]
        if ch=='"':
            i+=1
            while i<len(s):
                if s[i]=='\\': i+=2; continue
                if s[i]=='"': i+=1; break
                i+=1
            continue
        if ch=="'":
            i+=1
            while i<len(s):
                if s[i]=='\\': i+=2; continue
                if s[i]=="'": i+=1; break
                i+=1
            continue
        if ch in '([{': stack.append(ch)
        elif ch in ')]}':
            if not stack or stack[-1] != pairs[ch]:
                raise SystemExit(f'Delimiter mismatch: {p}')
            stack.pop()
        i+=1
    if stack: raise SystemExit(f'Unclosed delimiter: {p}')
print('Delimiter sanity passed')
PY

echo '[9/10] Track and reorder wiring'
grep -q 'V9LatestOrder(latestOrder, state.products, vm, onCart, onTrack = { onOrder(latestOrder.id) })' "$APP/ui/V9Design.kt"
grep -q 'currentProducts.firstOrNull' "$APP/ui/V9Design.kt"

echo '[10/10] No stale V8Design file'
test ! -e "$APP/ui/V8Design.kt"
test -s "$APP/ui/V9Design.kt"

echo 'V9 source validation PASSED'
