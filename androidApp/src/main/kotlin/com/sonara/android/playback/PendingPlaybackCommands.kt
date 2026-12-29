package com.sonara.android.playback

import timber.log.Timber

internal class PendingPlaybackCommands {
    private val commands = ArrayDeque<() -> Unit>()
    var ready = false
        private set

    fun defer(command: () -> Unit): Boolean {
        if (ready) return false
        // A service that never connects must not collect every tap for the life of the
        // process. The newest intent matters most, so the oldest queued commands go first.
        while (commands.size >= MAX_PENDING_COMMANDS) commands.removeFirst()
        commands.addLast(command)
        return true
    }

    fun connected() {
        ready = true
        // Drain a snapshot: a command that disconnects, defers again or throws must not
        // strand the rest of the queue behind a ready flag that blocks new deferrals.
        val pending = commands.toList()
        commands.clear()
        for ((index, command) in pending.withIndex()) {
            if (!ready) {
                // Disconnected mid-drain; keep what has not run for the next connection.
                pending.subList(index, pending.size).forEach { defer(it) }
                break
            }
            try {
                command.invoke()
            } catch (error: Exception) {
                // One bad deferred command must not crash the connecting scope or
                // strand the commands behind it; drop it and keep draining.
                Timber.w(error, "Deferred playback command failed")
            }
        }
    }

    fun disconnected() {
        ready = false
    }

    fun clear() = commands.clear()

    private companion object {
        const val MAX_PENDING_COMMANDS = 64
    }
}
