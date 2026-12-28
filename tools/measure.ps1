# Open the synthetic book in Vərəq before running. One unlocked phone only.
param([int]$Turns = 10, [int]$DelayMs = 800)
$ErrorActionPreference = 'Stop'
$package = 'az.velum'
$model = adb shell getprop ro.product.model
$api = adb shell getprop ro.build.version.sdk
$size = (adb shell wm size | Select-Object -Last 1)
if ($size -notmatch '(\d+)x(\d+)') { throw 'Cannot read screen dimensions' }
$width = [int]$Matches[1]
$height = [int]$Matches[2]
if ($width -ge $height) { throw 'Use portrait orientation' }
if (-not ((adb shell dumpsys window windows | Select-String 'mCurrentFocus') -match $package)) {
    throw 'Keep Vərəq in the foreground'
}
$right = [int]($width * 0.92)
$left = [int]($width * 0.08)
$bottom = [int]($height * 0.86)
$endY = [int]($height * 0.76)
$folder = Join-Path $PWD ("metrics-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $folder | Out-Null
"Model $model API $api $size" | Out-File "$folder/device.txt"
adb shell dumpsys gfxinfo $package reset | Out-Null
$rows = foreach ($index in 1..$Turns) {
    if ($index % 2 -eq 1) {
        adb shell input swipe $right $bottom $left $endY 440 | Out-Null
    } else {
        adb shell input swipe $left $bottom $right $endY 440 | Out-Null
    }
    Start-Sleep -Milliseconds $DelayMs
    $summary = adb shell dumpsys meminfo $package
    $summary | Out-File "$folder/memory-$index.txt"
    $total = ($summary | Select-String '^\s*TOTAL(?: PSS)?:?\s+(\d+)' | Select-Object -First 1)
    if ($total) {
        [PSCustomObject]@{ Turn=$index; PssKiB=[int]$total.Matches[0].Groups[1].Value }
    }
}
$rows | Export-Csv -NoTypeInformation "$folder/after-turn.csv"
adb shell dumpsys gfxinfo $package framestats | Out-File "$folder/frames.txt"
$rows | Measure-Object -Property PssKiB -Maximum
