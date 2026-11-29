package br.unicamp.bandeco.core.update

object VersionCompare {

    /**
     * Compara duas versões semânticas (ex.: `v1.1.0` e `1.0.0`).
     * Retorna > 0 se `a > b`, < 0 se `a < b`, e 0 se equivalentes.
     */
    fun compare(a: String, b: String): Int {
        val pa = parse(a)
        val pb = parse(b)
        val maxLen = maxOf(pa.numbers.size, pb.numbers.size)
        for (i in 0 until maxLen) {
            val va = pa.numbers.getOrElse(i) { 0 }
            val vb = pb.numbers.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        // Versão estável (sem sufixo pre-release) é maior que pre-release de mesmo número.
        return when {
            pa.preRelease == null && pb.preRelease != null -> 1
            pa.preRelease != null && pb.preRelease == null -> -1
            pa.preRelease != null && pb.preRelease != null -> pa.preRelease.compareTo(pb.preRelease)
            else -> 0
        }
    }

    fun isNewer(candidate: String, current: String): Boolean =
        compare(candidate, current) > 0

    private data class SemVer(
        val numbers: List<Int>,
        val preRelease: String?,
    )

    private fun parse(raw: String): SemVer {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        if (cleaned.isBlank()) return SemVer(listOf(0), null)

        val dashIndex = cleaned.indexOf('-')
        val core = if (dashIndex >= 0) cleaned.substring(0, dashIndex) else cleaned
        val pre = if (dashIndex >= 0) cleaned.substring(dashIndex + 1).takeIf { it.isNotBlank() } else null

        val nums = core.split('.').map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
        return SemVer(nums.ifEmpty { listOf(0) }, pre)
    }
}
