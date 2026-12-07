package com.jarvis.os.ai.core

data class DownloadStepOutcome(
    val modelId: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val progressPercent: Int,
    val completed: Boolean,
    val statusCode: String,
    val message: String
)

class ModelDownloadService {
    private val progressByModel = LinkedHashMap<String, Long>()

    fun currentDownloadedBytes(modelId: String): Long =
        progressByModel[modelId.trim()] ?: 0L

    fun advanceOneChunk(
        modelId: String,
        isNetworkConnected: Boolean = true,
        isMeteredConnection: Boolean = false,
        freeStorageMb: Long = 4096L,
        wifiOnly: Boolean = true
    ): DownloadStepOutcome {
        val spec = ModelRegistry.findById(modelId) ?: ModelRegistry.defaultCatalog().first()
        val existing = currentDownloadedBytes(spec.modelId)
        val allowance = ModelDownloadPlanner.planDownload(
            model = spec,
            existingBytes = existing,
            isNetworkConnected = isNetworkConnected,
            isMeteredConnection = isMeteredConnection,
            freeStorageMb = freeStorageMb,
            wifiOnly = wifiOnly
        )
        val totalBytes = spec.sizeMb * 1024L * 1024L

        return when (allowance) {
            is DownloadAllowance.Paused -> DownloadStepOutcome(
                modelId = spec.modelId,
                downloadedBytes = existing,
                totalBytes = totalBytes,
                progressPercent = ((existing * 100L) / totalBytes.coerceAtLeast(1L)).toInt().coerceIn(0, 100),
                completed = existing >= totalBytes,
                statusCode = allowance.reasonCode,
                message = allowance.reason
            )
            is DownloadAllowance.Permitted -> {
                val range = allowance.plan.nextChunkRange()
                val nextBytes = if (range == null) {
                    totalBytes
                } else {
                    (range.last + 1L).coerceAtMost(totalBytes)
                }
                progressByModel[spec.modelId] = nextBytes
                val pct = ((nextBytes * 100L) / totalBytes.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                val done = nextBytes >= totalBytes
                DownloadStepOutcome(
                    modelId = spec.modelId,
                    downloadedBytes = nextBytes,
                    totalBytes = totalBytes,
                    progressPercent = pct,
                    completed = done,
                    statusCode = if (done) "DL_COMPLETE" else "DL_CHUNK_OK",
                    message = if (done) "Download complete for ${spec.displayName}" else "Downloaded chunk up to $pct%"
                )
            }
        }
    }
}
