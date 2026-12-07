package com.jarvis.os.services.security

import java.security.MessageDigest

data class AuditEntry(
    val index: Long,
    val timestampMs: Long,
    val eventType: String,
    val redactedDetail: String,
    val previousHash: String,
    val entryHash: String
)

class AuditChain {
    private val entries = ArrayList<AuditEntry>()
    private var latestHash: String = "GENESIS"

    fun append(eventType: String, rawDetail: String, timestampMs: Long = System.currentTimeMillis()): AuditEntry {
        val cleanType = SecretRedactor.redact(eventType.trim()).take(80)
        val cleanDetail = SecretRedactor.redact(rawDetail.trim()).take(400)
        val idx = entries.size.toLong()
        val prev = latestHash
        val payload = "$idx|$timestampMs|$cleanType|$cleanDetail|$prev"
        val digest = sha256Hex(payload)
        val entry = AuditEntry(
            index = idx,
            timestampMs = timestampMs,
            eventType = cleanType,
            redactedDetail = cleanDetail,
            previousHash = prev,
            entryHash = digest
        )
        entries.add(entry)
        latestHash = digest
        return entry
    }

    fun verifyChain(): Boolean {
        var expectedPrev = "GENESIS"
        for (entry in entries) {
            if (entry.previousHash != expectedPrev) return false
            val payload = "${entry.index}|${entry.timestampMs}|${entry.eventType}|${entry.redactedDetail}|${entry.previousHash}"
            if (sha256Hex(payload) != entry.entryHash) return false
            expectedPrev = entry.entryHash
        }
        return true
    }

    fun snapshot(): List<AuditEntry> = entries.toList()

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
