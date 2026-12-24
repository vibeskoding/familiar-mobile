package com.vibeskoding.familiar.app.terminal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Real threads, for the tests that need them. */
internal class TestDispatchers(
    val background: CoroutineDispatcher = Dispatchers.Default,
    val blocking: CoroutineDispatcher = Dispatchers.IO,
)
