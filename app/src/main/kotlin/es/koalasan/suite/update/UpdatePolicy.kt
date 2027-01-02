package es.koalasan.suite.update
internal object UpdatePolicy {
    private const val CHECK_MS = 90_000L
    private const val SNOOZE_MS = 6L * 60L * 60L * 1000L
    fun shouldCheck(manual: Boolean, now: Long, last: Long) = manual || last <= 0 || now < last || now - last >= CHECK_MS
    fun shouldPrompt(manual: Boolean, now: Long, version: Long, dismissed: Long, time: Long) =
        manual || version != dismissed || time <= 0 || now < time || now - time >= SNOOZE_MS
    fun percent(bytes: Long, total: Long) =
        if (total <= 0) 0 else (bytes.coerceIn(0L, total).toDouble() * 100.0 / total).toInt()
}
