<#
.SYNOPSIS
    Installer & Virtual Audio Setup Helper untuk Rr Pro EQ Windows
#>

param(
    [switch]$SkipVbCable
)

$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   RR PRO EQ WINDOWS - SETUP & VIRTUAL AUDIO INSTALLER    " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host ""

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$InstallTarget = Join-Path $env:LOCALAPPDATA "RrProEQ\App"
New-Item -ItemType Directory -Path $InstallTarget -Force | Out-Null

# Cari file EXE di folder installer atau folder induk
$ExeCandidate = @()
foreach ($dir in @($ScriptDir, (Split-Path -Parent $ScriptDir), "$env:USERPROFILE\Downloads")) {
    if (Test-Path $dir) {
        $found = Get-ChildItem -Path $dir -Filter "RrProEQ-Windows*.exe" -ErrorAction SilentlyContinue
        if ($found) { $ExeCandidate += $found }
    }
}
$LatestExe = $ExeCandidate | Sort-Object LastWriteTime -Descending | Select-Object -First 1

if ($null -ne $LatestExe) {
    $DestExe = Join-Path $InstallTarget "RrProEQ-Windows.exe"
    Copy-Item -Path $LatestExe.FullName -Destination $DestExe -Force
    Unblock-File -Path $DestExe -ErrorAction SilentlyContinue
    Write-Host "[1/3] RrProEQ-Windows.exe disiapkan di: $DestExe" -ForegroundColor Green

    # Buat shortcut di Desktop
    try {
        $WshShell = New-Object -ComObject WScript.Shell
        $Shortcut = $WshShell.CreateShortcut((Join-Path ([Environment]::GetFolderPath("Desktop")) "Rr Pro EQ.lnk"))
        $Shortcut.TargetPath = $DestExe
        $Shortcut.WorkingDirectory = $InstallTarget
        $Shortcut.Save()
        Write-Host "      Shortcut Desktop 'Rr Pro EQ.lnk' dibuat." -ForegroundColor Gray
    } catch {}
} else {
    Write-Host "[1/3] File RrProEQ-Windows.exe belum ada di folder lokal (akan diunduh otomatis saat build CI selesai)." -ForegroundColor Yellow
}

# 2. Cek apakah VB-Cable sudah terpasang
$CableDetected = $false
try {
    $AudioEndpoints = Get-CimInstance -ClassName Win32_SoundDevice -ErrorAction SilentlyContinue
    if ($AudioEndpoints | Where-Object { $_.Name -like "*CABLE*" -or $_.Name -like "*VB-Audio*" }) {
        $CableDetected = $true
    }
} catch {}

if ($CableDetected) {
    Write-Host "[2/3] VB-CABLE Virtual Audio Device sudah terdeteksi di Windows." -ForegroundColor Green
} elseif ($SkipVbCable) {
    Write-Host "[2/3] Instalasi VB-CABLE dilewati (-SkipVbCable)." -ForegroundColor Yellow
} else {
    Write-Host "[2/3] Memeriksa paket VB-CABLE..." -ForegroundColor Cyan
    $BundledZip = Get-ChildItem -Path $ScriptDir -Filter "*VBCABLE*.zip" -ErrorAction SilentlyContinue | Select-Object -First 1
    $TempCableDir = Join-Path $env:TEMP "RrProEQ_VBCable_Setup"
    New-Item -ItemType Directory -Path $TempCableDir -Force | Out-Null

    if ($null -ne $BundledZip) {
        Expand-Archive -Path $BundledZip.FullName -DestinationPath $TempCableDir -Force
    } else {
        $ZipUrl = "https://download.vb-audio.com/Download_CABLE/VBCABLE_Driver_Pack43.zip"
        $ZipOut = Join-Path $TempCableDir "VBCABLE_Driver_Pack43.zip"
        try {
            Write-Host "      Mengunduh paket resmi VB-CABLE dari vb-audio.com..." -ForegroundColor Gray
            Invoke-WebRequest -Uri $ZipUrl -OutFile $ZipOut -UseBasicParsing -TimeoutSec 45
            Expand-Archive -Path $ZipOut -DestinationPath $TempCableDir -Force
        } catch {
            Write-Host "      Unduhan otomatis gagal/offline. Membuka halaman resmi VB-CABLE..." -ForegroundColor Yellow
            Start-Process "https://vb-audio.com/Cable/" -ErrorAction SilentlyContinue
        }
    }

    $SetupExe = Get-ChildItem -Path $TempCableDir -Filter "VBCABLE_Setup_x64.exe" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($null -ne $SetupExe) {
        Write-Host "      Menjalankan installer driver VB-CABLE (setujui prompt Admin/Driver jika muncul)..." -ForegroundColor Cyan
        Start-Process -FilePath $SetupExe.FullName -ArgumentList "-i" -Verb RunAs -Wait -ErrorAction SilentlyContinue
    }
}

# 3. Jalankan aplikasi jika tersedia
$RunTarget = Join-Path $InstallTarget "RrProEQ-Windows.exe"
if (Test-Path $RunTarget) {
    Write-Host "[3/3] Menjalankan Rr Pro EQ..." -ForegroundColor Green
    Start-Process -FilePath $RunTarget
} else {
    Write-Host "[3/3] Selesai menyiapkan environment. Letakkan RrProEQ-Windows.exe lalu jalankan." -ForegroundColor Cyan
}
