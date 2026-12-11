$ErrorActionPreference = "Stop"

Write-Host "1. Setting session environment variables for Android SDK..."
$env:ANDROID_HOME = "C:\Users\PC\AppData\Local\Android\Sdk"
$env:ANDROID_SDK_ROOT = "C:\Users\PC\AppData\Local\Android\Sdk"

Write-Host "2. Checking adb devices..."
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices

Write-Host "3. Starting Appium server in background with SDK environment..."
# Stop existing node processes
Stop-Process -Name "node" -ErrorAction SilentlyContinue
Start-Sleep -Seconds 2

# Start appium in background job
$appiumJob = Start-Job -ScriptBlock {
    $env:ANDROID_HOME = "C:\Users\PC\AppData\Local\Android\Sdk"
    $env:ANDROID_SDK_ROOT = "C:\Users\PC\AppData\Local\Android\Sdk"
    appium
}

# Wait for Appium to start (up to 15 seconds)
Write-Host "Waiting for Appium server to start..."
$ready = $false
for ($i = 0; $i -lt 15; $i++) {
    Start-Sleep -Seconds 1
    try {
        $res = Invoke-WebRequest -Uri "http://127.0.0.1:4723/status" -UseBasicParsing -ErrorAction SilentlyContinue
        if ($res.StatusCode -eq 200) {
            $ready = $true
            break
        }
    } catch {}
}

if (-not $ready) {
    Write-Error "Appium server failed to start."
    Stop-Job $appiumJob
    Remove-Job $appiumJob
    exit 1
}

Write-Host "Appium server is running successfully!"

Write-Host "4. Running npm test..."
Push-Location "C:\Users\PC\AndroidStudioProjects\SmartInventorySystem\sis-android\appium-tests"
try {
    npm test
} finally {
    Pop-Location
    Write-Host "5. Cleaning up Appium background job..."
    Stop-Job $appiumJob
    Remove-Job $appiumJob
    Stop-Process -Name "node" -ErrorAction SilentlyContinue
}
Write-Host "Test execution completed."
