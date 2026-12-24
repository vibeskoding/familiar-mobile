package com.vibeskoding.familiar.app

import android.os.Build
import android.os.Process
import android.os.StrictMode
import android.os.strictmode.Violation
import java.util.concurrent.Executor

/**
 * Debug-build guards (TE-120, engineering standard 6): StrictMode watches the main thread for disk, network and slow
 * calls and the process for the VM violations listed in [vmPolicy]. A violation is never
 * silent: the caller chooses the [GuardReaction], and the least of them is the log.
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
        // detectAll(): main-thread disk reads and writes, network, slow calls, resource mismatches, unbuffered I/O.
        val builder = StrictMode.ThreadPolicy.Builder().detectAll()
        // Except explicit garbage collection: the platform's own activity leak check (detectActivityLeaks below) asks
        // for one when an activity closes, which is no fault of ours. detekt forbids the call in our code.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) builder.permitExplicitGc()
        react(
            reaction,
            log = { builder.penaltyLog() },
            crash = { builder.penaltyDeath() },
            listen = { executor, listener -> builder.penaltyListener(executor) { listener(it) } },
        )
        return builder.build()
    }

    private fun vmPolicy(reaction: GuardReaction): StrictMode.VmPolicy {
        val builder = StrictMode.VmPolicy.Builder()
            // Standard 6: no stream, cursor or session may be dropped without being closed.
            .detectLeakedClosableObjects()
            // Standard 5 and 6: a SQLite database or cursor that is not closed (the store arrives with TE-06).
            .detectLeakedSqlLiteObjects()
            // Standard 6: an Activity that stays reachable after it finishes.
            .detectActivityLeaks()
            // Standard 6: a receiver or service connection that is never unregistered.
            .detectLeakedRegistrationObjects()
            // Security: a file:// URI handed to another app (file sharing and the update installer).
            .detectFileUriExposure()
            // Security: a content URI that is shared without a grant.
            .detectContentUriWithoutPermission()
            // Plan: the only network call besides SSH is the update check, which must be HTTPS. The platform calls
            // every connection without TLS cleartext, so [SshTraffic] tells the encrypted SSH connections apart.
            .detectCleartextNetwork()
            // Correctness: a UI service obtained from a non-visual context (API 30).
            .detectIncorrectContextUse()
            // Security: an Intent built from untrusted data and launched unsafely (API 31).
            .detectUnsafeIntentLaunch()
        // Not detected, on purpose: detectUntaggedSockets (every SSH socket is untagged and would crash the app once
        // the connection manager exists) and detectNonSdkApiUsage (a dependency may use a hidden API that is not ours).
        react(
            reaction,
            log = { builder.penaltyLog() },
            crash = { builder.penaltyListener(callingThread) { if (!SshTraffic.isBehind(it)) endProcess() } },
            listen = { executor, listener ->
                builder.penaltyListener(executor) { if (!SshTraffic.isBehind(it)) listener(it) }
            },
        )
        return builder.build()
    }

    /** What the platform's own death penalty does; that penalty cannot be given an exception. */
    private fun endProcess() = Process.killProcess(Process.myPid())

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
