$ErrorActionPreference = "Stop"

$ZipFile = Get-ChildItem "$env:USERPROFILE\Downloads\RrProEQ-Unified-Android-VST3-v33*.zip" |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $ZipFile) {
    Write-Error "File RrProEQ-Unified-Android-VST3-v33.zip tidak ditemukan di folder Downloads!"
    exit 1
}

$Token = Read-Host "Tempel Token GitHub (centang scope repo + workflow)"
if ([string]::IsNullOrWhiteSpace($Token)) {
    Write-Error "Token GitHub tidak boleh kosong."
    exit 1
}

$WorkDir = "$env:USERPROFILE\Downloads\RrProEQ-Unified-Repo"
if (Test-Path $WorkDir) {
    Remove-Item -Recurse -Force $WorkDir
}
New-Item -ItemType Directory -Path $WorkDir | Out-Null
Expand-Archive -Path $ZipFile.FullName -DestinationPath $WorkDir -Force

$ProjectDir = if (Test-Path "$WorkDir\RrProEQ") { "$WorkDir\RrProEQ" } else { $WorkDir }
Set-Location $ProjectDir

git init
git branch -M main
git config user.name "Stev303"
git config user.email "Stev303@users.noreply.github.com"
git add -A -f
git commit -m "Update website preset & Gemini AI guide exclusively for Android"
git remote add origin "https://Stev303:${Token}@github.com/Stev303/RrProEQ.git"
git push -u origin main --force
git remote set-url origin "https://github.com/Stev303/RrProEQ.git"

Write-Host "Push berhasil! Website GitHub Pages akan otomatis diperbarui di https://stev303.github.io/RrProEQ/" -ForegroundColor Green
