param(
    [Parameter(Mandatory=$true)] [string]$Label,
    [ValidateSet("bench","showcase")] [string]$Mode = "bench",
    [ValidateSet("subtle_vanilla","cinematic","low_end_potato","disabled")] [string]$Preset = "subtle_vanilla",
    [ValidateSet("vanilla","shaders","shaders_ferrum")] [string]$ModStack = "vanilla",
    [string]$HeapMax = "3G",
    [int]$WarmupSec = 6,
    [int]$MeasureSec = 15,
    [string]$ScreenshotName = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$runDir = Join-Path $root "fabric\run"
Set-Location $root

$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot'

# Reset fresh deterministic world copy
$saveDst = Join-Path $runDir "saves\emberleaf_bench"
if (Test-Path $saveDst) { Remove-Item -Recurse -Force $saveDst }
Copy-Item -Recurse -Force (Join-Path $runDir "world_template") $saveDst

# Reset deterministic 1080p options.txt
Copy-Item -Force (Join-Path $runDir "options.template.txt") (Join-Path $runDir "options.txt")

# Configure companion mods cleanly per stack
$modsDir = Join-Path $runDir "mods"
Get-ChildItem $modsDir -Filter "*.jar" -ErrorAction SilentlyContinue | Remove-Item -Force
$cacheDir = Join-Path $runDir "compat_cache"
$irisCfg = Join-Path $runDir "config\iris.properties"

if ($ModStack -eq "shaders" -or $ModStack -eq "shaders_ferrum") {
    Copy-Item -Force (Join-Path $cacheDir "sodium-fabric-0.9.4+mc26.3.jar") $modsDir
    Copy-Item -Force (Join-Path $cacheDir "iris-fabric-1.12.3+mc26.3.jar") $modsDir
    if ($ModStack -eq "shaders_ferrum") {
        Copy-Item -Force (Join-Path $cacheDir "ferrum-hypernova-1.0.0+mc26.3-fabric-purejava.jar") $modsDir
    }
    Set-Content -Path $irisCfg -Value @(
        "#Iris Config",
        "enableShaders=true",
        "shaderPack=MakeUp-UltraFast-9.1d.zip",
        "maxShadowRenderDistance=12",
        "allowUnknownShaders=true"
    ) -Encoding UTF8
} else {
    if (Test-Path $irisCfg) { Remove-Item -Force $irisCfg }
}

$env:EMBERLEAF_JVM_ARGS = "-Xms1G -Xmx$HeapMax -XX:+UseG1GC"
$env:EMBERLEAF_BENCH_LABEL = $Label
$env:EMBERLEAF_BENCH_WORLD = "emberleaf_bench"
$env:EMBERLEAF_BENCH_MODE = $Mode
$env:EMBERLEAF_BENCH_PRESET = $Preset
$env:EMBERLEAF_BENCH_WARMUP_SEC = "$WarmupSec"
$env:EMBERLEAF_BENCH_MEASURE_SEC = "$MeasureSec"
if ($ScreenshotName) {
    $env:EMBERLEAF_BENCH_SCREENSHOT = $ScreenshotName
} else {
    Remove-Item Env:EMBERLEAF_BENCH_SCREENSHOT -ErrorAction SilentlyContinue
}

Write-Host "=== Running $Label (Mode=$Mode, Preset=$Preset, Stack=$ModStack, -Xmx$HeapMax, 1920x1080) ==="
& .\gradlew.bat :fabric:runClient --no-daemon --no-configuration-cache
if ($LASTEXITCODE -ne 0) {
    throw "runClient exited with code $LASTEXITCODE for $Label"
}
