import { createServer } from "node:http";
import { GoogleGenAI } from "@google/genai";

const port = Number(process.env.PORT || 8080);
const apiKey = process.env.GEMINI_API_KEY;
const model = process.env.GEMINI_MODEL || "gemini-3.5-flash-lite";
const maxPerMinute = Number(process.env.MAX_REQUESTS_PER_MINUTE || 12);
const requestLog = new Map();
const ai = apiKey ? new GoogleGenAI({ apiKey }) : null;

const responseSchema = {
  type: "OBJECT",
  properties: {
    reply: { type: "STRING" },
    eq_delta_db: { type: "ARRAY", items: { type: "NUMBER" } },
    compressor_threshold_db: { type: "NUMBER" },
    compressor_ratio: { type: "NUMBER" },
    compressor_attack_ms: { type: "NUMBER" },
    compressor_release_ms: { type: "NUMBER" },
    bass_enhancement_amount: { type: "NUMBER" },
    limiter_ceiling_db: { type: "NUMBER" }
  },
  required: ["reply", "eq_delta_db"]
};

function json(res, status, body) {
  res.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store"
  });
  res.end(JSON.stringify(body));
}

function isRateLimited(ip) {
  const now = Date.now();
  const hits = (requestLog.get(ip) || []).filter(time => now - time < 60_000);
  if (hits.length >= maxPerMinute) return true;
  hits.push(now);
  requestLog.set(ip, hits);
  return false;
}

async function readBody(req) {
  let data = "";
  for await (const chunk of req) {
    data += chunk;
    if (data.length > 24_000) throw new Error("request_too_large");
  }
  return JSON.parse(data || "{}");
}

const server = createServer(async (req, res) => {
  if (req.method === "GET" && req.url === "/health") return json(res, 200, { ok: true });
  if (req.method !== "POST" || req.url !== "/v1/assistant") return json(res, 404, { error: "not_found" });
  if (!ai) return json(res, 503, { error: "assistant_backend_not_configured" });

  const ip = (req.headers["x-forwarded-for"] || "").split(",")[0].trim() || req.socket.remoteAddress || "unknown";
  if (isRateLimited(ip)) return json(res, 429, { error: "rate_limit_exceeded" });

  try {
    const body = await readBody(req);
    const command = String(body.command || "").trim().slice(0, 1600);
    const analysis = body.analysis;
    const current = body.current;
    if (!command || !analysis || !current) return json(res, 400, { error: "command_analysis_and_current_dsp_required" });

    const prompt = `
You are the audio-analysis and DSP parameter planner inside Rr Pro EQ.
Interpret the complete Indonesian or English user request, including multiple simultaneous problems and negations.
Use the measured audio analysis and current DSP values below; do not invent audio data. Treat peak/rms as dBFS measurements and the 31 spectrum values as normalized analyzer values.
Return only the required JSON change set:
- eq_delta_db must contain exactly 31 numbers in ISO index order (20 Hz through 20 kHz), each between -3 and +3 dB.
- Return small corrective deltas, not a complete replacement curve.
- Correct all clauses in the user request. If the request says bass is weak and treble is sharp, positive low-frequency deltas and negative high-frequency deltas should both appear.
- Use compressor fields only when they address measured dynamics or the request. Use bass enhancement only for low-band problems. Lower limiter ceiling only if measured peak indicates insufficient headroom.
- Preserve the current overall sound and avoid large boosts. Explain the actual measurements and proposed changes briefly in reply.
User request: ${command}
Measured audio analysis JSON: ${JSON.stringify(analysis)}
Current DSP JSON: ${JSON.stringify(current)}
`;

    const result = await ai.models.generateContent({
      model,
      contents: prompt,
      config: {
        responseMimeType: "application/json",
        responseSchema,
        temperature: 0.15,
        maxOutputTokens: 1000
      }
    });

    const proposed = JSON.parse(result.text || "{}");
    if (!Array.isArray(proposed.eq_delta_db) || proposed.eq_delta_db.length !== 31) {
      return json(res, 502, { error: "invalid_dsp_plan" });
    }
    proposed.eq_delta_db = proposed.eq_delta_db.map(value =>
      Number.isFinite(Number(value)) ? Math.max(-3, Math.min(3, Number(value))) : 0
    );
    return json(res, 200, proposed);
  } catch (error) {
    if (error?.message === "request_too_large") return json(res, 413, { error: "request_too_large" });
    if (error instanceof SyntaxError) return json(res, 400, { error: "invalid_json" });
    console.error("assistant request failed", error?.message || error);
    return json(res, 502, { error: "ai_request_failed" });
  }
});

server.listen(port, "0.0.0.0", () => console.log(`AI assistant backend listening on ${port}`));
