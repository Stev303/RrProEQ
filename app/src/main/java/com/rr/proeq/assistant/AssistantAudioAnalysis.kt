package com.rr.proeq.assistant

data class AssistantAudioAnalysis(
    val spectrum31: List<Float>,
    val peakDbfs: Float,
    val rmsDbfs: Float,
    val spectralCentroidHz: Float
)
