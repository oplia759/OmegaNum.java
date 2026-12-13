# Builds every OmegaNum project and collects the jars into build\dists.
# Each project shares the same core sources but has its own loader/version setup.

$ErrorActionPreference = 'Continue'
$root = $PSScriptRoot
$dists = Join-Path $root 'build\dists'
New-Item -ItemType Directory -Force $dists | Out-Null

$prism = 'C:\Users\boonthi\AppData\Roaming\PrismLauncher\java'
$java17 = "$prism\java-runtime-gamma"      # 1.20.1
$java21 = "$prism\java-runtime-delta"      # 1.21.1
$java25 = "$env:USERPROFILE\scoop\apps\temurin25-jdk\current"  # 26.4 + Loom builds

$projects = @(
    @{ Dir = '.';                 Java = $java17; Label = '1.20.1-forge' },
    @{ Dir = 'mc1.21.1';           Java = $java21; Label = '1.21.1-forge' },
    @{ Dir = 'mc1.21.1-neoforge';  Java = $java21; Label = '1.21.1-neoforge' },
    @{ Dir = 'mc1.21.1-fabric';    Java = $java25; Label = '1.21.1-fabric' },
    @{ Dir = 'mc26.4-fabric';      Java = $java25; Label = '26.4-fabric' }
)

$failed = @()
foreach ($p in $projects) {
    $dir = Join-Path $root $p.Dir
    if (-not (Test-Path (Join-Path $dir 'gradlew.bat'))) {
        Write-Host "SKIP $($p.Label): no gradlew.bat" -ForegroundColor Yellow
        continue
    }
    Write-Host "=== BUILD $($p.Label) ===" -ForegroundColor Cyan
    $env:JAVA_HOME = $p.Java
    Push-Location $dir
    try {
        & .\gradlew.bat build --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { $failed += $p.Label; Write-Host "FAILED $($p.Label)" -ForegroundColor Red }
    } finally {
        Pop-Location
    }
    Get-ChildItem (Join-Path $dir 'build\libs') -Filter '*.jar' -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch '(sources|javadoc)' } |
        ForEach-Object {
            $dest = Join-Path $dists $_.Name
            Copy-Item $_.FullName $dest -Force
            Write-Host "  -> $dest"
        }
}

if ($failed.Count -eq 0) {
    Write-Host "All projects built." -ForegroundColor Green
} else {
    Write-Host "Failed: $($failed -join ', ')" -ForegroundColor Red
    exit 1
}
