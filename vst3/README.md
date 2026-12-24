# Rr Pro EQ — VST3 Edition (Studio One & Fender Studio Pro)

Versi plugin **VST3 (64-bit)** dari **Rr Pro EQ** yang dirancang khusus agar berjalan mulus, ringan, dan bebas latensi di **PreSonus Studio One** serta **Fender Studio Pro**.

## Fitur Utama
- **31-Band ISO Parametric Equalizer (20 Hz – 20 kHz):** Kurva respon bercahaya interaktif (drag titik band, double-click reset), RTA Spectrum Analyzer real-time, pilihan tipe filter (`BELL`, `L-SHF`, `H-SHF`, `L-CUT`, `H-CUT`), serta 31 graphic fader.
- **Studio Dynamics & Master Knobs:** Compressor soft-knee (`Threshold`, `Ratio`, `Attack`, `Release`, `Knee`, `Makeup`, `Auto Makeup`), `Clarity`, `Virtualizer`, `Surround`, serta Brickwall `Limiter` (`Drive` & `Ceiling`) + meteran VU/GR.
- **Auto 360° 3D Audio Rotation:** Rotasi spasial `Clockwise`, `Counter-Clockwise`, dan `Ping-Pong` dengan radar visualizer real-time.
- **Preset Bawaan & Gemini AI JSON Bridge:** Memuat semua 7 preset bawaan (*Flat Studio*, *Rr Setting global*, *Vocal Presence & Air*, *Deep Punchy Bass*, *Acoustic & Pop Warmth*, *360° Live Concert Orbit*, *Gaming Footsteps & Detail*) serta tombol **GEMINI AI JSON** untuk tukar-menukar preset JSON dengan versi Android **Rr Pro EQ**.

## Cara Instalasi ke Studio One / Fender Studio Pro
1. Unduh hasil build **`Rr-Pro-EQ-VST3-Windows-x64.zip`** dari tab **Actions** (atau **Releases**) di GitHub setelah melakukan push.
2. Ekstrak file ZIP sehingga muncul folder **`Rr Pro EQ.vst3`**.
3. Salin folder **`Rr Pro EQ.vst3`** ke direktori standar VST3 Windows:
   ```text
   C:\Program Files\Common Files\VST3\Rr Pro EQ.vst3
   ```
   *(Atau klik kanan `install_vst3_windows.bat` -> **Run as administrator**).*
4. Buka **Studio One** atau **Fender Studio Pro**, buka **Options -> Locations -> VST Plug-Ins**, pastikan `C:\Program Files\Common Files\VST3` terdaftar, lalu klik **Rescan** (atau restart DAW).
5. Cari **`Rr Pro EQ`** di Browser Effects dan tarik ke track vokal, instrumen, atau Master Bus.
