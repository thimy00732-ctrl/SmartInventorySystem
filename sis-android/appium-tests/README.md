# Android UI tests with Selenium and Appium

The project is a native Android Compose app, so Selenium alone cannot drive its APK. This suite uses Selenium WebDriver JavaScript against an Appium UiAutomator2 server to exercise the real app on an Android emulator or test device.

## Scenarios included

- Warehouse staff can open inventory and see the advanced batch/manufacture-date/expiry-date filters.
- Staff cannot see the Admin-only inventory valuation menu; Admin can.
- Staff can open the import receipt list and draft form.
- Full UI workflow: STAFF creates and submits a receipt, a different ADMIN approves it, STAFF confirms it, and the imported batch becomes visible in inventory. The test also verifies receipt authorship, approver, quantity, available stock, and weighted-average cost directly in the QA database.

`run-qa-workflow.ps1` creates a uniquely named database from `docs/schema.sql` (without executing its `CREATE DATABASE` or `USE warehouse_db` lines), creates isolated QA users and data, builds the APK for port 18080, and starts a backend using a database-scoped QA SQL account. It never writes to `warehouse_db` and refuses to use ports 18080 or 4723 if they are already occupied. The new QA database and scoped SQL user are intentionally retained for inspection; the temporary backend/Appium listeners are stopped afterward. Existing backend on port 8080 is left untouched.

Appium uses `noReset=false` to clear local app data between tests. Use an emulator dedicated to testing, not a device whose saved app session must be preserved.

## Prerequisites

- JDK 17 for the Android build; the backend Gradle toolchain also requires the JDK version declared by `sis-backend/build.gradle.kts`.
- Android SDK/ADB, Node.js, a running emulator, and MySQL 8 with a local admin account allowed to create schemas and database users.
- Appium Server and its UiAutomator2 driver.

Install Appium and its Android driver:

```powershell
npm install --global appium
appium driver install uiautomator2
appium
```

Install the JavaScript test dependencies from this folder:

```powershell
npm install
```

Start an emulator in Android Studio's Device Manager, then confirm it is available:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices -l
```

Start an emulator in Android Studio's Device Manager, then confirm it is available:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices -l
```

## Run the isolated full workflow

From this directory, set the JDK paths needed by Android and backend Gradle, then run the launcher. MySQL admin credentials are prompted securely when `MYSQL_ADMIN_PASSWORD` is not set. The launcher generates one-time QA account passwords and never prints them.

```powershell
$env:ANDROID_JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot'
$env:BACKEND_JAVA_HOME = 'C:\path\to\backend-jdk'
$env:MYSQL_ADMIN_USER = 'root'
.\run-qa-workflow.ps1
```

If the two projects use the same compatible JDK, `JAVA_HOME` can be used instead. The QA schema and generated receipt remain in MySQL after the run. Remove that specific `warehouse_appium_test_*` schema and matching `appium_*` SQL account manually only after inspecting/retaining any required test evidence.

For smoke/permission tests against an already-running test backend, set `TEST_STAFF_EMAIL`, `TEST_STAFF_PASSWORD`, `TEST_ADMIN_EMAIL`, `TEST_ADMIN_PASSWORD`, then run `npm test`. Missing credentials cause role-based scenarios to be reported as skipped; that does not count as a full workflow pass.
