from pathlib import Path
import re, zipfile, subprocess, hashlib, json
root = Path(__file__).resolve().parents[1]
errors=[]
kt = list((root/'app/src').rglob('*.kt'))

# Structural balance check ignoring strings/comments.
def balance(text):
    pairs={'(':')','{':'}','[':']'}; stack=[]
    i=0; state='code'
    while i<len(text):
        c=text[i]; n=text[i+1] if i+1<len(text) else ''
        if state=='code':
            if c=='/' and n=='/': state='line'; i+=2; continue
            if c=='/' and n=='*': state='block'; i+=2; continue
            if c=='"':
                if text[i:i+3]=='"""': state='triple'; i+=3; continue
                state='string'; i+=1; continue
            if c=="'": state='char'; i+=1; continue
            if c in pairs: stack.append(c)
            elif c in pairs.values():
                if not stack or pairs[stack.pop()]!=c: return False
            i+=1
        elif state=='line':
            if c=='\n': state='code'
            i+=1
        elif state=='block':
            if c=='*' and n=='/': state='code'; i+=2
            else: i+=1
        elif state=='string':
            if c=='\\': i+=2
            elif c=='"': state='code'; i+=1
            else: i+=1
        elif state=='char':
            if c=='\\': i+=2
            elif c=="'": state='code'; i+=1
            else: i+=1
        else:
            if text[i:i+3]=='"""': state='code'; i+=3
            else: i+=1
    return not stack and state in {'code','line'}

for p in kt:
    if not balance(p.read_text(errors='ignore')):
        errors.append(f'Unbalanced Kotlin delimiters: {p}')

all_text='\n'.join(p.read_text(errors='ignore') for p in kt)
for needle,msg in [
    ('AppDatabase','Room/AppDatabase remnant'),
    ('CartDao','Room CartDao remnant'),
    ('RoomCartRepository','Room repository remnant'),
    ('id("com.google.devtools.ksp")','KSP plugin remnant'),
    ('RoyalBlueDeep','stale missing colour reference'),
]:
    if needle in all_text: errors.append(msg)

# External intents must be centralized in the defensive utility.
for p in kt:
    if p.name != 'ExternalActions.kt' and 'startActivity(' in p.read_text(errors='ignore'):
        errors.append(f'Direct startActivity outside ExternalActions: {p}')

# Core feature checks.
checks={
    'transparent_home_logo': 'jic_logo_transparent' in (root/'app/src/main/java/com/janushan/icecream/ui/components/Components.kt').read_text(),
    'customer_account': (root/'app/src/main/java/com/janushan/icecream/ui/CustomerAccountScreen.kt').exists() and 'composable("account")' in (root/'app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt').read_text(),
    'password_reset': 'sendCustomerPasswordReset' in (root/'app/src/main/java/com/janushan/icecream/ui/AppViewModel.kt').read_text(),
    'safe_intents': (root/'app/src/main/java/com/janushan/icecream/ui/ExternalActions.kt').exists(),
    'notification_route_guard': 'val safeRoute = startRoute' in (root/'app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt').read_text(),
    'account_auth_listener': 'AuthStateListener' in (root/'app/src/main/java/com/janushan/icecream/ui/AppViewModel.kt').read_text(),

    'customer_account_material3_optin': '@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)' in (root/'app/src/main/java/com/janushan/icecream/ui/CustomerAccountScreen.kt').read_text(),
    'customer_account_logo_import': 'import com.janushan.icecream.ui.components.JanushanLogo' in (root/'app/src/main/java/com/janushan/icecream/ui/CustomerAccountScreen.kt').read_text(),
    'jic_launcher_label': '<string name="app_name">JIC</string>' in (root/'app/src/main/res/values/strings.xml').read_text(),
    'version_1_9_0': 'versionName = "1.9.0"' in (root/'app/build.gradle.kts').read_text(),
}
for k,v in checks.items():
    if not v: errors.append(f'Feature check failed: {k}')

# JavaScript syntax.
func = root/'functions/index.js'
if func.exists():
    r=subprocess.run(['node','--check',str(func)],capture_output=True,text=True)
    if r.returncode: errors.append('Cloud Functions syntax check failed: '+r.stderr.strip())

print('KOTLIN_FILES', len(kt))
print('CHECKS', json.dumps(checks, sort_keys=True))
if errors:
    print('FAIL')
    for e in errors: print('-',e)
    raise SystemExit(1)
print('PASS')
