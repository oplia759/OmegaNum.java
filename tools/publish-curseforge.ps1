# Uploads the built mod jar to CurseForge.
#
# Usage:
#   $env:CURSEFORGE_TOKEN = "your-api-token"
#   .\tools\publish-curseforge.ps1 -ProjectId 1234567
#
# The project id is the number in your CurseForge project URL
# (curseforge.com/minecraft/mc-mods/<slug> -> use the numeric id from the
# project's "Project ID" in the CurseForge author dashboard).
param(
    [Parameter(Mandatory = $true)][string]$ProjectId,
    [string]$Jar = (Join-Path $PSScriptRoot "..\build\libs\omeganum-1.0.0.jar"),
    [string]$ChangelogFile = (Join-Path $PSScriptRoot "..\CHANGELOG.md"),
    [string]$ReleaseType = "release",
    [string[]]$GameVersions = @("1.20.1", "Forge", "Java 17")
)

$ErrorActionPreference = "Stop"

$token = $env:CURSEFORGE_TOKEN
if (-not $token) {
    throw "Set the CURSEFORGE_TOKEN environment variable first (CurseForge author dashboard -> API token)."
}
if (-not (Test-Path $Jar)) {
    throw "Jar not found: $Jar - run .\gradlew.bat build first."
}

$changelog = if (Test-Path $ChangelogFile) { Get-Content $ChangelogFile -Raw } else { "" }
$displayName = "OmegaNum " + ((Get-Item $Jar).BaseName -replace '^omeganum-', '')

$metadata = @{
    changelog     = $changelog
    changelogType = "markdown"
    displayName   = $displayName
    gameVersions  = $GameVersions
    releaseType   = $ReleaseType
} | ConvertTo-Json -Depth 4

$metaFile = Join-Path $env:TEMP "omeganum-curseforge-metadata.json"
[IO.File]::WriteAllText($metaFile, $metadata, (New-Object System.Text.UTF8Encoding($false)))

try {
    $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if (-not $curl) {
        throw "curl.exe not found (it ships with Windows 10+)."
    }
    Write-Host "Uploading $Jar to CurseForge project $ProjectId ..."
    & $curl.Source -sS -X POST "https://minecraft.curseforge.com/api/projects/$ProjectId/uploadFile" `
        -H "X-Api-Token: $token" `
        -F "file=@$Jar" `
        -F "metadata=@$metaFile;type=application/json"
    if ($LASTEXITCODE -ne 0) {
        throw "curl failed with exit code $LASTEXITCODE"
    }
    Write-Host "Upload request finished. Check the CurseForge dashboard for the file status."
}
finally {
    Remove-Item $metaFile -ErrorAction SilentlyContinue
}
