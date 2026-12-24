package com.vibeskoding.familiar.app.adapter.update

import android.content.pm.PackageInstaller
import com.vibeskoding.familiar.core.update.UpdateFailure
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class InstallFailureTest {
    @Test
    fun everyStatusOfAndroidHasItsReason() {
        val expected = mapOf(
            PackageInstaller.STATUS_FAILURE to UpdateFailure.Unknown,
            PackageInstaller.STATUS_FAILURE_ABORTED to UpdateFailure.Cancelled,
            PackageInstaller.STATUS_FAILURE_BLOCKED to UpdateFailure.Blocked,
            PackageInstaller.STATUS_FAILURE_CONFLICT to UpdateFailure.Conflict,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE to UpdateFailure.Incompatible,
            PackageInstaller.STATUS_FAILURE_INVALID to UpdateFailure.WrongFile,
            PackageInstaller.STATUS_FAILURE_STORAGE to UpdateFailure.NoSpace,
            PackageInstaller.STATUS_FAILURE_TIMEOUT to UpdateFailure.Unknown,
        )
        assertEquals(expected, expected.mapValues { (status, _) -> installFailureOf(status) })
    }
}
