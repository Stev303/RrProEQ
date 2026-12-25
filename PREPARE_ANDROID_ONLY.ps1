$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $repoRoot

# Remove files that conflict with this Android-only integrated source tree.
$removePaths = @(
    'vst3',
    '.github/workflows/build-vst3.yml',
    'keystores',
    'app/src/main/java/com/rr/proeq/modules/ProModulesTabHost.kt'
)

foreach ($relativePath in $removePaths) {
    $target = Join-Path $repoRoot $relativePath
    if (Test-Path -LiteralPath $target) {
        Remove-Item -LiteralPath $target -Recurse -Force
        Write-Host "Removed obsolete path: $relativePath"
    }
}

Write-Host 'Android-only cleanup complete. Review git status before committing.' -ForegroundColor Green
