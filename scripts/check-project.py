from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
required = [
    "settings.gradle.kts",
    "build.gradle.kts",
    "app/build.gradle.kts",
    "app/src/main/AndroidManifest.xml",
    "app/src/main/java/com/daymark/reminder/MainActivity.kt",
    "app/src/main/java/com/daymark/reminder/data/ReminderDatabase.kt",
    "app/src/main/java/com/daymark/reminder/domain/ReminderDomain.kt",
    "app/src/main/java/com/daymark/reminder/notifications/ReminderNotifications.kt",
    "TEST_REPORT.md",
]
for item in required:
    assert (root / item).is_file(), f"Missing required file: {item}"

manifest = ET.parse(root / "app/src/main/AndroidManifest.xml").getroot()
android = "{http://schemas.android.com/apk/res/android}"
permissions = {node.attrib.get(android + "name") for node in manifest.findall("uses-permission")}
assert "android.permission.INTERNET" not in permissions, "Internet permission found; app must stay offline"
assert "android.permission.POST_NOTIFICATIONS" in permissions
assert "android.permission.RECEIVE_BOOT_COMPLETED" in permissions
app_gradle = (root / "app/build.gradle.kts").read_text()
assert "minSdk = 26" in app_gradle and "compileSdk = 37" in app_gradle
assert 'id("org.jetbrains.kotlin.android")' not in app_gradle, "AGP 9 built-in Kotlin must not apply the external kotlin-android plugin"
source = (root / "app/src/main/java/com/daymark/reminder/domain/ReminderDomain.kt").read_text()
for marker in ["statusAt", "completeAt", "incompleteByCategory", "percentChange", "MonthWindow"]:
    assert marker in source, f"Domain behavior marker missing: {marker}"
print("PASS: project structure, manifest, offline permission boundary, API 37 config, built-in Kotlin, and core feature markers")
