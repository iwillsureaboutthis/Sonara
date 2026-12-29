package com.sonara.shared.backup

enum class AutoBackupFrequency(
    val intervalMillis: Long,
) {
    DAILY(24L * 60 * 60 * 1000),
    WEEKLY(7L * 24 * 60 * 60 * 1000),
    MONTHLY(30L * 24 * 60 * 60 * 1000),
    ;

    companion object {
        // A legacy, downgraded or corrupt setting must not crash the backup
        // screen that reads it; fall back to the Settings default.
        fun fromSetting(value: String): AutoBackupFrequency =
            entries.firstOrNull { it.name == value } ?: WEEKLY
    }
}

fun isAutoBackupDue(
    lastSuccessEpochMillis: Long,
    nowEpochMillis: Long,
    frequency: AutoBackupFrequency,
): Boolean =
    lastSuccessEpochMillis <= 0 ||
        (nowEpochMillis >= lastSuccessEpochMillis && nowEpochMillis - lastSuccessEpochMillis >= frequency.intervalMillis)
