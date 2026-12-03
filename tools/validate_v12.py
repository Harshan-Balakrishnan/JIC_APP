from pathlib import Path
import re, json
root = Path(__file__).resolve().parents[1]
checks = {}
app = (root/'app/src/main/java/com/janushan/icecream/ui/JanushanApp.kt').read_text()
v9 = (root/'app/src/main/java/com/janushan/icecream/ui/V9Design.kt').read_text()
models = (root/'app/src/main/java/com/janushan/icecream/domain/model/Models.kt').read_text()
fire = (root/'app/src/main/java/com/janushan/icecream/data/FirebaseRepositories.kt').read_text()
demo = (root/'app/src/main/java/com/janushan/icecream/data/DemoRepositories.kt').read_text()
wrapper = (root/'gradle/wrapper/gradle-wrapper.properties').read_text()
checks['menu_nested_vertical_scroll_removed'] = 'fun ExploreScreen' in app and 'LazyVerticalGrid(' not in app[app.index('fun ExploreScreen'):app.index('fun ProductDetailsScreen')]
checks['offers_route'] = 'composable("offers")' in app and 'fun OffersScreen' in app
checks['icecream_menu_icon'] = 'Tab("explore", "Menu", Icons.Default.Icecream)' in app
checks['multi_banner_model'] = 'bannerImageUrls: List<String>' in models
checks['mascot_controls_model'] = all(x in models for x in ['mascotHomeImageUrl','mascotOffersImageUrl','mascotMenuImageUrl','mascotCheckoutImageUrl','mascotSuccessImageUrl','mascotProfileImageUrl','mascotAdminImageUrl'])
checks['announcement_popup_controls'] = 'announcementEnabled' in models and 'announcementTitle' in models and 'announcementEnabled && announcementText.isNotBlank()' in v9
checks['firebase_persists_new_settings'] = all(x in fire for x in ['bannerImageUrls','mascotHomeImageUrl','mascotAdminImageUrl','announcementEnabled','announcementTitle'])
checks['demo_persists_new_settings'] = all(x in demo for x in ['bannerImageUrls','mascotHomeImageUrl','mascotAdminImageUrl','announcementEnabled','announcementTitle'])
checks['mascot_assets'] = all((root/'app/src/main/res/drawable-nodpi'/f).exists() for f in ['mascot_peek.png','mascot_offer.png','mascot_scoop.png','mascot_thumbs.png','mascot_wave.png','mascot_tub.png','mascot_birthday.png','mascot_christmas.png'])
checks['gradle_wrapper_9_5'] = 'gradle-9.5.0-bin.zip' in wrapper
checks['no_local_properties'] = not (root/'local.properties').exists()
checks['gradlew_executable'] = bool((root/'gradlew').stat().st_mode & 0o111)
print(json.dumps(checks, indent=2))
failed=[k for k,v in checks.items() if not v]
print('PASS' if not failed else 'FAIL: '+', '.join(failed))
raise SystemExit(1 if failed else 0)
