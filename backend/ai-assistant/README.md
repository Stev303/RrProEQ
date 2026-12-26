# Rr Pro EQ AI Assistant backend

This Cloud Run service receives a text command, live audio-analysis measurements, and the current DSP values. Gemini returns a structured change set; Android clamps every parameter locally before it can be previewed or applied. The service receives only the user command and aggregate measurements, not captured audio samples.

## Local run

Requires Node.js 20+ and a Gemini API key in the server environment:

```sh
export GEMINI_API_KEY="your-server-side-key"
npm install
npm start
```

The key stays in the server environment and must never be added to the Android app or this repository.

## Cloud Run

Deploy this directory as a Node.js service. Set `GEMINI_API_KEY` from Google Secret Manager and set `GEMINI_MODEL=gemini-3.5-flash-lite`. Keep request limits enabled and monitor model usage/cost. The service exposes `POST /v1/assistant` and `GET /health`.

After deployment, configure the Android build with the public service URL using the Gradle property `assistantApiUrl` or environment variable `AI_ASSISTANT_API_URL`. The URL is not a secret. No Gemini key belongs in the APK.

## Request shape

```json
{
  "command": "Bass kurang besar dan treble terlalu tajam",
  "analysis": {
    "spectrum31": [0.1, 0.2],
    "peakDbfs": -2.4,
    "rmsDbfs": -16.8,
    "spectralCentroidHz": 1800
  },
  "current": {
    "eqDb31": [0, 0],
    "compressor": {},
    "bassEnhancement": {},
    "limiterCeilingDb": -0.5
  }
}
```

Android validates the response shape and clamps every EQ delta to ±3 dB before DSP preview.
