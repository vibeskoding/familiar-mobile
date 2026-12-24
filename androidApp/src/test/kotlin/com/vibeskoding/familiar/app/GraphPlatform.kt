package com.vibeskoding.familiar.app

import android.content.Context
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope

/** A phone for the tests of the graph; without [phone] every read of the context fails with [NeedsPhone]. */
internal class GraphPlatform(
    override val scope: CoroutineScope,
    override val computers: ComputerRepository = FakeComputers(),
    private val phone: Context? = null,
) : Platform {
    override val context: Context get() = phone ?: throw NeedsPhone()
    override val clock: WallClock = WallClock { 0L }
    override val phoneState: PhoneState = InMemoryPhoneState()
    override val settings: SettingsStore = InMemorySettings()
    override val records: PhoneRecords get() = error("no feature may read a table while the graph is built")
}

internal class NeedsPhone : IllegalStateException("only a phone has a context")
