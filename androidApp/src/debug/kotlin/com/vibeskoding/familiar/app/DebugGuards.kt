package com.vibeskoding.familiar.app

import android.os.StrictMode
import android.os.strictmode.Violation
import java.util.concurrent.Executor

/**
 * Debug-build guards (TE-120, engineering standard 6): StrictMode watches the main thread for disk, network and slow
 * calls and the process for leaked closables, SQLite objects, activities and registrations. A violation is never
 * silent: it crashes the process unless the caller chose another [GuardReaction].
 */
internal object DebugGuards {
    private val callingThread = Executor { it.run() }

    /** Installs both policies for the whole process; call it once, as early as possible. O(1). */
    fun install(reaction: GuardReaction) {
        StrictMode.setThreadPolicy(threadPolicy(reaction))
        StrictMode.setVmPolicy(vmPolicy(reaction))
    }

    // CPD-OFF reason: the thread and VM policy builders share no interface, so these blocks cannot be merged.
    private fun threadPolicy(reaction: GuardReaction): StrictMode.ThreadPolicy {
        val builder = StrictMode.ThreadPolicy.Builder().detectAll()
        react(
            reaction,
            log = { builder.penaltyLog() },
            crash = { builder.penaltyDeath() },
            listen = { executor, listener -> builder.penaltyListener(executor) { listener(it) } },
        )
        return builder.build()
    }

    private fun vmPolicy(reaction: GuardReaction): StrictMode.VmPolicy {
        val builder = StrictMode.VmPolicy.Builder().detectAll()
        react(
            reaction,
            log = { builder.penaltyLog() },
            crash = { builder.penaltyDeath() },
            listen = { executor, listener -> builder.penaltyListener(executor) { listener(it) } },
        )
        return builder.build()
    }

    // CPD-ON

    /** Maps a [GuardReaction] onto the penalties a StrictMode builder offers; both builders share this one decision. */
    private fun react(
        reaction: GuardReaction,
        log: () -> Unit,
        crash: () -> Unit,
        listen: (Executor, (Violation) -> Unit) -> Unit,
    ) {
        when (reaction) {
            GuardReaction.Log -> log()

            GuardReaction.Crash -> {
                log()
                crash()
            }

            is GuardReaction.Record -> listen(callingThread) { reaction.record(it) }
        }
    }
}
