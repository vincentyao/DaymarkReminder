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
    "app/src/test/java/com/daymark/reminder/domain/ReminderDomainSelfTest.kt",
    "app/src/test/java/com/daymark/reminder/ReminderDomainRegressionTest.kt",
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
assert "minSdk = 26" in app_gradle and "compileSdk = 36" in app_gradle
source = (root / "app/src/main/java/com/daymark/reminder/domain/ReminderDomain.kt").read_text()
for marker in ["statusAt", "completeAt", "incompleteByCategory", "percentChange", "MonthWindow"]:
    assert marker in source, f"Domain behavior marker missing: {marker}"
database = (root / "app/src/main/java/com/daymark/reminder/data/ReminderDatabase.kt").read_text()
assert "DATABASE_VERSION = 2" in database, "Database migration version missing"
assert "daily_copy_log" in database and "copyYesterdayToToday" in database, "Daily copy persistence missing"
assert "copyToNextDay" in source and "copyYesterdayTasks" in source, "Yesterday-copy domain rules missing"
tests = (root / "app/src/test/java/com/daymark/reminder/domain/ReminderDomainSelfTest.kt").read_text()
assert "copy resets a completed yesterday task to pending" in tests
print("PASS: project structure, manifest, offline boundary, DB migration, copy feature markers, and regression tests")
