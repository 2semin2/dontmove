$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$sourcePath = Join-Path $repoRoot 'app\src\main\java\com\example\dontmove\GameScreen.kt'
$adbPath = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$normalSource = [IO.File]::ReadAllText($sourcePath)
$utf8 = New-Object Text.UTF8Encoding($false)
$evidenceRoot = Join-Path $repoRoot 'docs\verification'
$variants = @('control-1000', 'timer-500', 'timer-key-unit')
try {
    foreach ($variant in $variants) {
        $variantSource = $normalSource
        if ($variant -eq 'timer-500') {
            $variantSource = $normalSource.Replace('delay(minOf(1000L, leftMillis))', 'delay(minOf(500L, leftMillis))')
        }
        if ($variant -eq 'timer-key-unit') {
            $key = 'LaunchedEffect(isRunning)'
            $index = $normalSource.IndexOf($key)
            if ($index -lt 0) { throw 'Timer effect key not found' }
            $variantSource = $normalSource.Remove($index,$key.Length).Insert($index,'LaunchedEffect(Unit)')
        }
        if ($variant -ne 'control-1000' -and $variantSource -eq $normalSource) { throw 'Mutation failed' }
        $folder = Join-Path $evidenceRoot $variant
        New-Item -ItemType Directory -Force -Path $folder | Out-Null
        [IO.File]::WriteAllText($sourcePath,$variantSource,$utf8)
        [IO.File]::WriteAllText((Join-Path $folder 'GameScreen.kt.snapshot.txt'),$variantSource,$utf8)
        & (Join-Path $repoRoot 'gradlew.bat') :app:assembleDebug --offline --console=plain 2>&1 | Out-File -Encoding utf8 (Join-Path $folder 'build.txt')
        if ($LASTEXITCODE -ne 0) { throw "Build failed: $variant" }
        & $adbPath install -r (Join-Path $repoRoot 'app\build\outputs\apk\debug\app-debug.apk')
        if ($LASTEXITCODE -ne 0) { throw 'APK install failed' }
        & $adbPath logcat -c
        $result = & $adbPath shell am instrument -w -r -e class 'com.example.dontmove.GameVerificationTest#observeTimerAndPause' com.example.dontmove.test/androidx.test.runner.AndroidJUnitRunner
        $result | Out-File -Encoding utf8 (Join-Path $folder 'instrumentation.txt')
        & $adbPath logcat -d -v threadtime | Select-String 'DontMove_' | Out-File -Encoding utf8 (Join-Path $folder 'logcat.txt')
        & $adbPath pull /sdcard/Android/data/com.example.dontmove/files/verification $folder | Out-Null
        if (($result -join "`n") -notmatch 'OK \(1 test\)') { throw "Instrumentation failed: $variant" }
        Write-Output "COMPLETED $variant"
    }
} finally {
    [IO.File]::WriteAllText($sourcePath,$normalSource,$utf8)
    & (Join-Path $repoRoot 'gradlew.bat') :app:assembleDebug --offline --console=plain 2>&1 | Out-File -Encoding utf8 (Join-Path $evidenceRoot 'restored-build.txt')
    if ($LASTEXITCODE -ne 0) { throw 'Restored build failed' }
    & $adbPath install -r (Join-Path $repoRoot 'app\build\outputs\apk\debug\app-debug.apk')
    Write-Output 'RESTORED normal source and APK'
}