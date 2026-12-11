@echo off
echo ===================================================
echo  Building Rr Pro EQ VST3 (Windows x64 Release)
echo ===================================================
cmake -B build -A x64
if errorlevel 1 (
    echo [ERROR] CMake configuration failed. Pastikan Visual Studio + CMake sudah terpasang.
    pause
    exit /b 1
)
cmake --build build --config Release --parallel
if errorlevel 1 (
    echo [ERROR] Build gagal.
    pause
    exit /b 1
)
echo [OK] Build selesai! File VST3 berada di: build\RrProEQ_artefacts\Release\VST3\Rr Pro EQ.vst3
pause
