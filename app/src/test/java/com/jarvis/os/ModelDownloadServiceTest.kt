package com.jarvis.os

import com.jarvis.os.ai.core.ModelDownloadService
import com.jarvis.os.ai.core.ModelRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDownloadServiceTest {
    @Test
    fun downloadService_advancesChunkAndPausesOnMeteredNetwork() {
        val service = ModelDownloadService()
        val modelId = ModelRegistry.defaultCatalog().first().modelId

        val step1 = service.advanceOneChunk(
            modelId = modelId,
            isNetworkConnected = true,
            isMeteredConnection = false,
            freeStorageMb = 4096L,
            wifiOnly = true
        )
        assertEquals("DL_CHUNK_OK", step1.statusCode)
        assertTrue(step1.downloadedBytes > 0L)
        assertFalse(step1.completed)

        val paused = service.advanceOneChunk(
            modelId = modelId,
            isNetworkConnected = true,
            isMeteredConnection = true,
            freeStorageMb = 4096L,
            wifiOnly = true
        )
        assertEquals("DL_METERED_PAUSED", paused.statusCode)
        assertEquals(step1.downloadedBytes, paused.downloadedBytes)
    }
}
