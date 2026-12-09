package com.arclife.app.domain

/** What one collection sync must do. Keys are record ids. */
data class SyncPlan(
    val upload: Set<String>,
    val download: Set<String>,
    val deleteRemote: Set<String>,
    val deleteLocal: Set<String>
) {
    val isEmpty: Boolean get() = upload.isEmpty() && download.isEmpty() && deleteRemote.isEmpty() && deleteLocal.isEmpty()
}

/**
 * Three-way merge by content hash (pure, unit tested).
 * [local] and [remote] map key -> hash of the record now; [base] is key -> hash at the last
 * successful sync on this phone (empty on the first sync, so nothing is ever deleted then).
 * When both sides changed the same record, this phone wins (it is the one being used).
 */
object SyncPlanner {
    fun plan(local: Map<String, String>, remote: Map<String, String>, base: Map<String, String>): SyncPlan {
        val upload = HashSet<String>()
        val download = HashSet<String>()
        val deleteRemote = HashSet<String>()
        val deleteLocal = HashSet<String>()
        for (k in local.keys + remote.keys) {
            val l = local[k]
            val r = remote[k]
            val b = base[k]
            when {
                l != null && r != null -> when {
                    l == r -> Unit
                    l == b -> download += k // only the cloud changed
                    else -> upload += k // this phone changed (or both did: phone wins)
                }
                l != null -> if (b != null && b == l) deleteLocal += k else upload += k // deleted elsewhere, or new here
                r != null -> if (b != null && b == r) deleteRemote += k else download += k // deleted here, or new in the cloud
            }
        }
        return SyncPlan(upload, download, deleteRemote, deleteLocal)
    }

    /** Stable text for hashing: keys sorted, whole numbers without ".0" (Firestore turns ints into longs and floats into doubles). */
    fun canonical(map: Map<String, Any?>): String = map.keys.sorted().joinToString(",", "{", "}") { k -> "\"$k\":" + value(map[k]) }

    @Suppress("UNCHECKED_CAST")
    private fun value(v: Any?): String = when (v) {
        null -> "null"
        is Boolean -> v.toString()
        is Number -> {
            val d = v.toDouble()
            if (d == Math.floor(d) && !d.isInfinite() && kotlin.math.abs(d) < 1e15) d.toLong().toString()
            else String.format(java.util.Locale.ROOT, "%.6f", d).trimEnd('0').trimEnd('.')
        }
        is Map<*, *> -> canonical(v as Map<String, Any?>)
        is List<*> -> v.joinToString(",", "[", "]") { value(it) }
        else -> "\"" + v.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }

    fun hash(map: Map<String, Any?>): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-1").digest(canonical(map).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
