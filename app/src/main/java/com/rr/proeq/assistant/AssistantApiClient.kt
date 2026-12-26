package com.rr.proeq.assistant

import com.rr.proeq.model.RrProEqPreset
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AssistantApiClient {
    fun propose(
        endpoint: String,
        command: String,
        current: RrProEqPreset,
        analysis: AssistantAudioAnalysis
    ): MusicAssistantProposal? {
        if (endpoint.isBlank()) return null
        val base = endpoint.trim().trimEnd('/')
        val body = JSONObject()
            .put("command", command)
            .put("analysis", JSONObject()
                .put("spectrum31", JSONArray(analysis.spectrum31))
                .put("peakDbfs", analysis.peakDbfs.toDouble())
                .put("rmsDbfs", analysis.rmsDbfs.toDouble())
                .put("spectralCentroidHz", analysis.spectralCentroidHz.toDouble()))
            .put("current", JSONObject()
                .put("eqDb31", JSONArray(current.bands.sortedBy { it.index }.map { it.gainDb }))
                .put("compressor", JSONObject()
                    .put("enabled", current.compressor.enabled)
                    .put("thresholdDb", current.compressor.thresholdDb)
                    .put("ratio", current.compressor.ratio)
                    .put("attackMs", current.compressor.attackMs)
                    .put("releaseMs", current.compressor.releaseMs))
                .put("bassEnhancement", JSONObject().put("proModulesJson", current.proModulesJson ?: "{}"))
                .put("limiterCeilingDb", current.knobs.limiterCeilingDb))
        val connection = (URL("$base/v1/assistant").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) return null
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            AiDspParameterEngine.parseAndApply(response, current)
        } finally {
            connection.disconnect()
        }
    }
}
