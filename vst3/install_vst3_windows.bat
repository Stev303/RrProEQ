@echo off
set "SRC=build\RrProEQ_artefacts\Release\VST3\Rr Pro EQ.vst3"
if not exist "%SRC%" (
    if exist "Rr Pro EQ.vst3" set "SRC=Rr Pro EQ.vst3"
)
if not exist "%SRC%" (
    echo [ERROR] Folder "Rr Pro EQ.vst3" tidak ditemukan. Jalankan build_vst3_windows.bat atau ekstrak hasil build dulu.
    pause
    exit /b 1
)
set "DEST=C:\Program Files\Common Files\VST3\Rr Pro EQ.vst3"
echo Menyalin "%SRC%" ke "%DEST%" ...
xcopy "%SRC%" "%DEST%" /E /I /Y
if errorlevel 1 (
    echo [ERROR] Gagal menyalin. Jalankan file .bat ini dengan "Run as administrator"!
    pause
    exit /b 1
)
echo [SUKSES] Rr Pro EQ.vst3 berhasil dipasang! Buka Studio One / Fender Studio Pro lalu rescan plugin.
pause
