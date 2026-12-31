<div align="center">

<img src="assets/banner.svg" alt="My SofaLizeR" width="100%" />

<br />
<br />

**Binaural audio renderer for Android that transforms multichannel surround audio into immersive 3D stereo.**

Powered by FFmpeg and `libmysofa` inside a clean, lightweight interface. Comes with 7 on-demand HRTF profiles, Custom EQ support, and flexible output options to remux back into MKV video or export standalone FLAC/WAV audio.

<p>
  <a href="#-app-details">App Details</a> ·
  <a href="#-features">Features</a> ·
  <a href="#-hrtf-profiles">HRTF Profiles</a> ·
  <a href="#-credits">Credits</a> ·
  <a href="https://github.com/WinterFarmer/My-SofaLizeR/releases">Download</a>
</p>

<p>
  <img src="https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/language-Java-007396?style=flat-square&logo=openjdk&logoColor=white" alt="Language Java" />
  <img src="https://img.shields.io/badge/min%20SDK-API%2024%20(Nougat)-4CAF50?style=flat-square" alt="Min SDK API 24" />
  <img src="https://img.shields.io/badge/arch-arm64--v8a-1F6FEB?style=flat-square" alt="Arch arm64-v8a" />
  <br />
  <img src="https://img.shields.io/badge/version-v1.5-FF6B2B?style=flat-square" alt="Version v1.5" />
  <img src="https://img.shields.io/badge/engine-FFmpeg%20%2B%20libmysofa-D96A3B?style=flat-square" alt="Engine FFmpeg + libmysofa" />
  <img src="https://img.shields.io/badge/APK%20size-~7.6%20MB-8957E5?style=flat-square" alt="APK Size" />
</p>

</div>

---

## 📱 App Details

| Field | Value |
| :--- | :--- |
| **App Name** | My SofaLizeR |
| **Package / Application ID** | `com.winterfarmer.mysofalizer` |
| **Version Name** | `1.5` |
| **Engine** | FFmpeg 7.0 + `libmysofa` (`sofalizer` filter) |
| **Architecture** | `arm64-v8a` |
| **Minimum SDK** | Android 7.0 Nougat (API 24) |
| **Languages** | English, Indonesian (follows system language) |

---

## ✨ Features

* **Multichannel to Stereo Binaural Rendering:** Converts surround audio tracks (5.1 / 7.1 Dolby Digital, E-AC3, TrueHD, DTS, etc.) into spatial stereo sound optimized for headphones and IEMs.
* **Compact & Clean Interface:** Built natively with zero heavy UI libraries, keeping the APK lightweight (~7.6 MB) with a dark studio aesthetic and real-time audio metadata detection.
* **7 On-Demand HRTF Profiles + Custom `.sofa`:** Download curated HRTF profiles directly inside the app whenever needed, or load your own `.sofa` files from [sofaconventions.org](https://www.sofaconventions.org/mediawiki/index.php?title=Files).
* **Custom EQ Support:** Import Parametric EQ or Graphic EQ `.txt` presets from [AutoEQ](https://autoeq.app) to neutralize your headphone or IEM tuning right in the rendering chain.
* **Three Output Options:**
  * **Mux to MKV** — Copies the original video stream untouched while embedding the rendered binaural FLAC audio.
  * **Separate FLAC** — Exports lossless binaural stereo audio only (`.flac`).
  * **Separate WAV** — Exports uncompressed 24-bit PCM binaural stereo audio only (`.wav`).

---

## 🎧 HRTF Profiles

All 7 built-in presets are fetched on demand so the app stays small until you choose the profile you want:

| Profile | Target |
| :--- | :--- |
| **Aachen** | IEM |
| **ARI** | Headphone & IEM |
| **IRCAM BiLi** | IEM |
| **KEMAR** | Headphone & IEM |
| **SADIE II** | IEM |

---

## 🙏 Credits

My SofaLizeR would not be possible without these open-source projects and acoustic research databases:

### Core Engine & Tools
* **[FFmpeg](https://ffmpeg.org/)** — Multimedia processing engine and `sofalizer` audio filter.
* **[libmysofa](https://github.com/hoene/libmysofa)** by Christian Hoene — C library for reading AES69 SOFA (Spatially Oriented Format for Acoustics) HRTF files.
* **[SOFA Conventions](https://www.sofaconventions.org/)** — Standardized HRTF file format and public database directory.
* **[AutoEQ](https://autoeq.app/)** — Inspiration and compatible EQ preset format for headphone/IEM frequency compensation.

### HRTF Profile Datasets
* **Aachen HRTF Database** — Institute for Hearing Technology and Acoustics (IHTA), RWTH Aachen University.
* **ARI HRTF Database** — Acoustics Research Institute (ARI), Austrian Academy of Sciences.
* **IRCAM BiLi Database** — IRCAM & the Binaural Listening (BiLi) research consortium.
* **KEMAR HRTF Measurements** — MIT Media Lab (Bill Gardner & Keith Martin) using the Knowles Electronics Manikin for Acoustic Research.
* **SADIE II Database** — AudioLab, University of York (Spatial Audio for Domestic Interactive Entertainment).