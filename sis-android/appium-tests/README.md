# Android end-to-end tests (Appium + Selenium WebDriver)

The app is native Jetpack Compose, so these tests use Appium's UiAutomator2 driver with the Selenium WebDriver JavaScript API. The suite covers the UC29–UC39 inventory flows, including inventory list/detail, reservation and threshold validation, alert and ledger screens, staff read-only permissions, movement-history filters and transaction trace. UC29 and UC30–UC32 need `SIS_TEST_INVENTORY_PRODUCT`; UC38 needs the transaction's numeric ID in `SIS_TEST_TRANSACTION_ID` (the legacy `SIS_TEST_TRANSACTION_CODE` is also accepted). Backend/service correctness remains covered by Kotlin tests.

## Prerequisites

- Node.js 22 or newer and npm.
- Android emulator or device available to Appium (`adb devices` should list it).
- Appium server with UiAutomator2 installed (`appium driver list --installed`).
- Backend running at the app's configured emulator URL (`http://10.0.2.2:8080/`) for authenticated flows.
- An Admin and a warehouse-staff test account in the isolated test database.

Build and start Appium in separate terminals:

```powershell
Set-Location sis-android
.\gradlew.bat :app:assembleDebug
appium
```

Configure credentials in the test terminal; do not commit real credentials:

```powershell
$env:SIS_ADMIN_EMAIL = 'admin@example.test'
$env:SIS_ADMIN_PASSWORD = '<test-only-password>'
$env:SIS_STAFF_EMAIL = 'staff@example.test'
$env:SIS_STAFF_PASSWORD = '<test-only-password>'
$env:SIS_TEST_INVENTORY_PRODUCT = 'sample product name or SKU'
$env:SIS_TEST_TRANSACTION_ID = '7'
Set-Location sis-android\appium-tests
npm install
npm test
```

The login form validation test runs without account credentials. Admin/staff flows are skipped unless the corresponding email and password are set; UC29 and UC30–UC32 also need a seeded product name/SKU, and UC38 needs a seeded transaction ID. Set `ANDROID_APP_PATH` if the debug APK is not at `sis-android/app/build/outputs/apk/debug/app-debug.apk`; set `APPIUM_SERVER_URL`, `ANDROID_DEVICE_NAME`, or `ANDROID_UDID` to select a different server/device.

`appium:fullReset` is enabled so each test starts from a logged-out app state. Do not point the app at production services or production accounts.
