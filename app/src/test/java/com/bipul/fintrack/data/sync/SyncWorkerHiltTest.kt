package com.bipul.fintrack.data.sync

import android.content.Context
import androidx.work.WorkerParameters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito

class SyncWorkerHiltTest {

    @Test
    fun syncWorker_className_matchesExpectedPackage() {
        val mockContext = Mockito.mock(Context::class.java)
        val mockParams = Mockito.mock(WorkerParameters::class.java)

        val className = SyncWorker::class.java.name
        assertEquals("com.bipul.fintrack.data.sync.SyncWorker", className)
    }
}
