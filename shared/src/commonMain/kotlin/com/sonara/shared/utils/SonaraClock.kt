package com.sonara.shared.utils

import kotlin.time.Clock

object SonaraClock {
    fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()
}
