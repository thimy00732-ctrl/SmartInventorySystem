$ErrorActionPreference = 'Stop'
$testDirectory = Split-Path -Parent $MyInvocation.MyCommand.Path
$androidDirectory = Split-Path -Parent $testDirectory
$repositoryDirectory = Split-Path -Parent $androidDirectory
$backendDirectory = Join-Path $repositoryDirectory 'sis-backend'
$androidWrapper = Join-Path $androidDirectory 'gradlew.bat'
$backendWrapper = Join-Path $backendDirectory 'gradlew.bat'
$apkPath = Join-Path $androidDirectory 'app\build\outputs\apk\debug\app-debug.apk'
$serverLog = Join-Path $env:TEMP ('sis-appium-backend-' + [Guid]::NewGuid().ToString('N') + '.log')
$serverErrorLog = Join-Path $env:TEMP ('sis-appium-backend-error-' + [Guid]::NewGuid().ToString('N') + '.log')
$appiumLog = Join-Path $env:TEMP ('sis-appium-server-' + [Guid]::NewGuid().ToString('N') + '.log')
$appiumErrorLog = Join-Path $env:TEMP ('sis-appium-server-error-' + [Guid]::NewGuid().ToString('N') + '.log')
$backendProcess = $null
$appiumProcess = $null
$backendListenerId = $null
$appiumListenerId = $null
$runSucceeded = $false

function Wait-ForEndpoint([string]$url, [int]$timeoutSeconds) {
	$deadline = (Get-Date).AddSeconds($timeoutSeconds)
	while ((Get-Date) -lt $deadline) {
		try {
			return Invoke-RestMethod -Uri $url -TimeoutSec 3
		} catch {
			Start-Sleep -Seconds 2
		}
	}
	throw "Service did not become ready: $url"
}

function Stop-LaunchedProcess([int]$processId) {
	if ($processId -gt 0) {
		Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
	}
}

$originalEnvironment = @{}
$environmentKeys = @(
	'DB_URL', 'DB_USER', 'DB_PASSWORD', 'JAVA_TOOL_OPTIONS',
	'TEST_STAFF_EMAIL', 'TEST_STAFF_PASSWORD', 'TEST_ADMIN_EMAIL', 'TEST_ADMIN_PASSWORD',
	'MYSQL_ADMIN_PASSWORD', 'MYSQL_ADMIN_USER', 'QA_DB_NAME', 'QA_DB_USER', 'QA_DB_PASSWORD',
	'QA_PRODUCT_ID', 'QA_STAFF_USER_ID', 'QA_ADMIN_USER_ID', 'QA_PRODUCT_SKU', 'QA_PRODUCT_NAME',
	'QA_BATCH_CODE', 'QA_RECEIPT_NOTE', 'ANDROID_APP_PATH', 'ANDROID_UDID', 'APPIUM_SERVER_URL',
	'ANDROID_HOME', 'ANDROID_SDK_ROOT', 'JAVA_HOME', 'APPIUM_TEST_PATTERN'
)
foreach ($key in $environmentKeys) {
	$originalEnvironment[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
}

try {
	if (-not $env:MYSQL_ADMIN_PASSWORD) {
		$securePassword = Read-Host 'MySQL admin password (used only to create a fresh QA database)' -AsSecureString
		$env:MYSQL_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
			[Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
		)
	}
	if (-not $env:MYSQL_ADMIN_USER) { $env:MYSQL_ADMIN_USER = 'root' }
	$androidJavaHome = if ($env:ANDROID_JAVA_HOME) { $env:ANDROID_JAVA_HOME } else { $env:JAVA_HOME }
	$backendJavaHome = if ($env:BACKEND_JAVA_HOME) { $env:BACKEND_JAVA_HOME } else { $env:JAVA_HOME }
	if (-not $androidJavaHome -or -not (Test-Path (Join-Path $androidJavaHome 'bin\java.exe'))) {
		throw 'Set ANDROID_JAVA_HOME or JAVA_HOME to an installed JDK for the Android build.'
	}
	if (-not $backendJavaHome -or -not (Test-Path (Join-Path $backendJavaHome 'bin\java.exe'))) {
		throw 'Set BACKEND_JAVA_HOME or JAVA_HOME to an installed backend JDK.'
	}
	if (-not (Test-Path $androidWrapper) -or -not (Test-Path $backendWrapper)) {
		throw 'Gradle wrappers were not found in the Android and backend project folders.'
	}

	$androidSdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
	$adb = Join-Path $androidSdk 'platform-tools\adb.exe'
	if (-not (Test-Path $adb)) { throw "Android SDK adb was not found: $adb" }
	$devices = & $adb devices
	$deviceLine = $devices | Where-Object { $_ -match '^emulator-\d+\s+device$' } | Select-Object -First 1
	if (-not $deviceLine) { throw 'Start an Android emulator and verify it with adb devices before running the workflow.' }
	$env:ANDROID_UDID = ($deviceLine -split '\s+')[0]

	Write-Host 'Building the Android debug APK for the isolated backend on port 18080...'
	$env:JAVA_HOME = $androidJavaHome
	& $androidWrapper -p $androidDirectory :app:assembleDebug '-PapiBaseUrl=http://10.0.2.2:18080/'
	if ($LASTEXITCODE -ne 0) { throw 'Android APK build failed.' }
	Write-Host 'Installing the QA-targeted APK on the dedicated emulator...'
	& $adb install -r $apkPath
	if ($LASTEXITCODE -ne 0) { throw 'Installing the QA-targeted APK failed.' }

	if (-not (Test-Path (Join-Path $testDirectory 'node_modules\mysql2'))) {
		Write-Host 'Installing Appium test dependencies...'
		Push-Location $testDirectory
		try { & npm.cmd install } finally { Pop-Location }
		if ($LASTEXITCODE -ne 0) { throw 'Installing Appium test dependencies failed.' }
	}

	Write-Host 'Creating a new isolated schema and dedicated QA database user...'
	$setupJson = & node (Join-Path $testDirectory 'setup-qa-data.mjs')
	if ($LASTEXITCODE -ne 0) { throw 'QA database setup failed.' }
	$qa = ($setupJson -join "`n") | ConvertFrom-Json

	$env:JAVA_HOME = $backendJavaHome
	$env:DB_URL = "jdbc:mysql://localhost:3306/$($qa.databaseName)"
	$env:DB_USER = $qa.dbUser
	$env:DB_PASSWORD = $qa.dbPassword
	$env:JAVA_TOOL_OPTIONS = "-Dconfig.file=$(Join-Path $testDirectory 'backend-test.conf')"
	$env:TEST_STAFF_EMAIL = $qa.staffEmail
	$env:TEST_STAFF_PASSWORD = $qa.staffPassword
	$env:TEST_ADMIN_EMAIL = $qa.adminEmail
	$env:TEST_ADMIN_PASSWORD = $qa.adminPassword
	$env:QA_DB_NAME = $qa.databaseName
	$env:QA_DB_USER = $qa.dbUser
	$env:QA_DB_PASSWORD = $qa.dbPassword
	$env:QA_PRODUCT_ID = [string]$qa.productId
	$env:QA_STAFF_USER_ID = [string]$qa.staffUserId
	$env:QA_ADMIN_USER_ID = [string]$qa.adminUserId
	$env:QA_PRODUCT_SKU = $qa.productSku
	$env:QA_PRODUCT_NAME = $qa.productName
	$env:QA_BATCH_CODE = $qa.batchCode
	$env:QA_RECEIPT_NOTE = $qa.receiptNote
	$env:ANDROID_APP_PATH = $apkPath
	$env:APPIUM_SERVER_URL = 'http://127.0.0.1:4723'

	if (Get-NetTCPConnection -State Listen -LocalPort 18080,4723 -ErrorAction SilentlyContinue) {
		throw 'Port 18080 or 4723 is already in use; refusing to affect an existing process.'
	}

	Write-Host "Starting QA backend on port 18080 using schema $($qa.databaseName)..."
	$backendProcess = Start-Process -FilePath $backendWrapper -ArgumentList @('-p', $backendDirectory, 'run') `
		-WorkingDirectory $backendDirectory -PassThru -RedirectStandardOutput $serverLog -RedirectStandardError $serverErrorLog
	$health = Wait-ForEndpoint 'http://127.0.0.1:18080/health/database' 180
	if ($health.database -ne 'connected') { throw 'QA backend database health check failed.' }
	$loginBody = @{ email = $qa.staffEmail; password = $qa.staffPassword } | ConvertTo-Json -Compress
	$loginCheck = Invoke-RestMethod -Uri 'http://127.0.0.1:18080/api/auth/login' -Method Post `
		-ContentType 'application/json' -Body $loginBody
	if ([int]$loginCheck.user_id -ne [int]$qa.staffUserId) { throw 'Generated QA account could not authenticate against the isolated backend.' }
	$backendListenerId = [int](Get-NetTCPConnection -State Listen -LocalPort 18080 | Select-Object -First 1).OwningProcess

	$appiumCommand = Get-Command appium.cmd -ErrorAction SilentlyContinue
	if (-not $appiumCommand) { $appiumCommand = Get-Command appium -ErrorAction SilentlyContinue }
	if (-not $appiumCommand) { throw 'Appium is not installed or not available on PATH.' }
	$env:ANDROID_HOME = $androidSdk
	$env:ANDROID_SDK_ROOT = $androidSdk
	Write-Host "Starting Appium for $($env:ANDROID_UDID)..."
	$appiumProcess = Start-Process -FilePath $appiumCommand.Source -ArgumentList @('--address', '127.0.0.1', '--port', '4723') `
		-PassThru -RedirectStandardOutput $appiumLog -RedirectStandardError $appiumErrorLog
	$null = Wait-ForEndpoint 'http://127.0.0.1:4723/status' 90
	$appiumListenerId = [int](Get-NetTCPConnection -State Listen -LocalPort 4723 | Select-Object -First 1).OwningProcess
	if ($appiumProcess.HasExited -or $appiumListenerId -le 0) {
		throw 'Appium stopped before the test session could be created.'
	}

	Write-Host "Running tests against $($qa.databaseName). This database is intentionally retained for inspection."
	Push-Location $testDirectory
	try {
		if ($env:APPIUM_TEST_PATTERN) {
			& npm.cmd test -- --test-name-pattern $env:APPIUM_TEST_PATTERN
		} else {
			& npm.cmd test
		}
	} finally { Pop-Location }
	if ($LASTEXITCODE -ne 0) { throw 'One or more Appium tests failed.' }

	$runSucceeded = $true
	Write-Host "PASS: DRAFT -> PENDING -> APPROVED -> COMPLETED; batch $($qa.batchCode) is visible in inventory."
	Write-Host "QA database retained: $($qa.databaseName)"
} finally {
	Stop-LaunchedProcess $appiumListenerId
	Stop-LaunchedProcess $backendListenerId
	if ($backendProcess -and -not $backendProcess.HasExited) {
		Stop-Process -Id $backendProcess.Id -Force -ErrorAction SilentlyContinue
	}
	if ($appiumProcess -and -not $appiumProcess.HasExited) {
		Stop-Process -Id $appiumProcess.Id -Force -ErrorAction SilentlyContinue
	}
	foreach ($key in $environmentKeys) {
		[Environment]::SetEnvironmentVariable($key, $originalEnvironment[$key], 'Process')
	}
	if ($runSucceeded) {
		Remove-Item -LiteralPath $serverLog, $serverErrorLog, $appiumLog, $appiumErrorLog -ErrorAction SilentlyContinue
	} else {
		Write-Host "QA logs retained for troubleshooting: $serverLog, $serverErrorLog, $appiumLog, $appiumErrorLog"
	}
}
