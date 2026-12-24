package com.vibeskoding.familiar.app

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vibeskoding.familiar.adapter.cli.CliAdapterCopy
import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.app.adapter.ssh.KeystoreIdentity
import com.vibeskoding.familiar.app.adapter.ssh.SshjConnector
import com.vibeskoding.familiar.app.data.computer.SqlComputerRepository
import com.vibeskoding.familiar.app.data.store.AndroidStoreDriver
import com.vibeskoding.familiar.app.data.store.HostKeyFingerprint
import com.vibeskoding.familiar.app.data.store.StoreDatabase
import com.vibeskoding.familiar.app.data.store.StoreOpenResult
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.home.HomeModel
import com.vibeskoding.familiar.app.presentation.sessions.SessionPorts
import com.vibeskoding.familiar.app.presentation.sessions.SessionWatcher
import com.vibeskoding.familiar.app.ui.home.AgentCopy
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random

/** Builds the object graph of the process by hand (constructor injection). Nothing here does work before it is used. */
internal class AppContainer(context: Context, io: CoroutineDispatcher = Dispatchers.IO) {
    private val clock: () -> Long = System::currentTimeMillis

    /** Opened once, on the first use, and kept open as long as the process lives. */
    private val store: Outcome<FamiliarDatabase, RepositoryError> by lazy {
        when (val opened = AndroidStoreDriver.open(context)) {
            is StoreOpenResult.Opened -> Outcome.Success(StoreDatabase.create(opened.driver))

            is StoreOpenResult.StoreDowngradeDetected ->
                Outcome.Failure(RepositoryError.Unavailable("written by version ${opened.fileVersion}"))
        }
    }
    private val computers = SqlComputerRepository({ store }, io, clock)
    private val identity = KeystoreIdentity(io, Build.MODEL)
    private val ports = SessionPorts(SshjConnector(identity, io), CliSessionSource.factory, computers)

    /** The copy that names the agent. */
    val agentCopy = AgentCopy(CliAdapterCopy.worksWithLabel, CliAdapterCopy.commandName)

    /** Makes the state holder of the app's screen. */
    val homeModels: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeModel(
                computers = ComputersModel(computers, identity),
                saved = createSavedStateHandle(),
                watcherOf = { SessionWatcher(it, ports, Random.Default, clock) },
                fingerprintOf = { HostKeyFingerprint.of(it.blob) },
            )
        }
    }
}
