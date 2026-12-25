$ErrorActionPreference = 'Stop'

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw 'Git tidak ditemukan. Install Git for Windows terlebih dahulu.'
}

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $repoRoot

$cleanupScript = Join-Path $repoRoot 'PREPARE_ANDROID_ONLY.ps1'
if (Test-Path $cleanupScript) {
    & $cleanupScript
}

if (-not (Test-Path '.git')) {
    git init
    if ($LASTEXITCODE -ne 0) { throw 'git init gagal.' }
}

$branch = (git branch --show-current).Trim()
if (-not $branch) {
    git checkout -b main
    if ($LASTEXITCODE -ne 0) { throw 'Gagal membuat branch main.' }
} elseif ($branch -ne 'main') {
    Write-Warning "Branch aktif adalah '$branch', bukan 'main'. Push tetap memakai branch aktif ini."
}

$remote = git remote get-url origin 2>$null
if (-not $remote) {
    git remote add origin 'https://github.com/Stev303/RrProEQ.git'
    if ($LASTEXITCODE -ne 0) { throw 'Gagal menambahkan remote origin.' }
}

git add -A
if ($LASTEXITCODE -ne 0) { throw 'git add gagal.' }
git status --short

$hasChanges = git diff --cached --quiet
if ($LASTEXITCODE -eq 1) {
    git commit -m 'Integrate RrProEQ Android Pro DSP modules'
    if ($LASTEXITCODE -ne 0) { throw 'git commit gagal.' }
} elseif ($LASTEXITCODE -ne 0) {
    throw 'Gagal memeriksa perubahan staged.'
} else {
    Write-Host 'Tidak ada perubahan baru untuk di-commit.'
}

Write-Host 'Push ke GitHub. Jika diminta login, gunakan Git Credential Manager atau browser sign-in.'
git push -u origin $branch
if ($LASTEXITCODE -ne 0) {
    throw 'Push gagal. Jika remote memiliki commit yang belum ada secara lokal, lakukan git pull --rebase dan selesaikan konflik; jangan gunakan --force tanpa memahami dampaknya.'
}
Write-Host 'Push selesai. Periksa GitHub > Actions untuk hasil build APK Android.' -ForegroundColor Green
