package ro.hackathon.taskvault.crypto

/**
 * Lanț de hash-uri pentru jurnal (tamper-evident):
 *   hash_n = SHA-256( hash_{n-1} || canonical(id, username, action, targetId, details, timestamp) )
 * Dacă cineva modifică sau șterge o intrare din mijloc, toate hash-urile de după nu se mai potrivesc.
 */
object AuditChain {
    val GENESIS: String = "0".repeat(64)

    data class Entry(
        val id: String,
        val username: String,
        val action: String,
        val targetId: String?,
        val details: String?,
        val timestamp: Long,
        val prevHash: String,
        val hash: String,
    )

    fun computeHash(prevHash: String, id: String, username: String, action: String,
                    targetId: String?, details: String?, timestamp: Long): String {
        val body = CryptoBox.canonical(id, username, action, targetId ?: "", details ?: "", timestamp.toString())
        return CryptoBox.hex(CryptoBox.sha256(prevHash.toByteArray(Charsets.US_ASCII), body))
    }

    /** Returnează indexul primei intrări invalide, sau null dacă lanțul e intact. Intrările trebuie să fie în ordine. */
    fun firstBroken(entries: List<Entry>): Int? {
        var prev = GENESIS
        entries.forEachIndexed { i, e ->
            if (e.prevHash != prev) return i
            val h = computeHash(e.prevHash, e.id, e.username, e.action, e.targetId, e.details, e.timestamp)
            if (h != e.hash) return i
            prev = e.hash
        }
        return null
    }
}
