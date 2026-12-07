package com.jarvis.os.ai.core

data class DownloadChunkPlan(
    val modelId: String,
    val totalBytes: Long,
    val alreadyDownloadedBytes: Long,
    val chunkSizeBytes: Long = 1024L * 1024L * 4L,
    val wifiOnly: Boolean = true
) {
    fun remainingBytes(): Long = (totalBytes - alreadyDownloadedBytes).coerceAtLeast(0L)

    fun totalChunks(): Int {
        if (totalBytes <= 0L) return 0
        val step = chunkSizeBytes.coerceAtLeast(1024L)
        return ((totalBytes + step - 1L) / step).toInt()
    }

    fun nextChunkRange(): LongRange? {
        if (isComplete() || totalBytes <= 0L) return null
        val start = alreadyDownloadedBytes.coerceAtLeast(0L)
        val end = (start + chunkSizeBytes.coerceAtLeast(1024L) - 1L).coerceAtMost(totalBytes - 1L)
        return start..end
    }

    fun progressPercent(): Int {
        if (totalBytes <= 0L) return 0
        return ((alreadyDownloadedBytes.coerceIn(0L, totalBytes) * 100L) / totalBytes)
            .toInt()
            .coerceIn(0, 100)
    }

    fun isComplete(): Boolean = totalBytes > 0L && alreadyDownloadedBytes >= totalBytes
}

sealed class DownloadAllowance {
    data class Permitted(val plan: DownloadChunkPlan) : DownloadAllowance()
    data class Paused(val reasonCode: String, val reason: String) : DownloadAllowance()
}

object ModelDownloadPlanner {
    fun planDownload(
        model: LocalModelSpec,
        existingBytes: Long = 0L,
        isNetworkConnected: Boolean = true,
        isMeteredConnection: Boolean = false,
        freeStorageMb: Long = 4096L,
        wifiOnly: Boolean = true
    ): DownloadAllowance {
        val totalBytes = model.sizeMb * 1024L * 1024L
        val safeExisting = existingBytes.coerceIn(0L, totalBytes)
        val remainingMb = ((totalBytes - safeExisting) / (1024L * 1024L)).coerceAtLeast(1L)

        if (!isNetworkConnected) {
            return DownloadAllowance.Paused("DL_OFFLINE", "No network connection available.")
        }
        if (wifiOnly && isMeteredConnection) {
            return DownloadAllowance.Paused("DL_METERED_PAUSED", "Paused on metered connection (Wi-Fi required).")
        }
        if (freeStorageMb < remainingMb + 256L) {
            return DownloadAllowance.Paused(
                "DL_LOW_STORAGE",
                "Insufficient free storage (${freeStorageMb}MB free, need ~${remainingMb + 256L}MB)."
            )
        }
        return DownloadAllowance.Permitted(
            DownloadChunkPlan(
                modelId = model.modelId,
                totalBytes = totalBytes,
                alreadyDownloadedBytes = safeExisting,
                wifiOnly = wifiOnly
            )
        )
    }
}
