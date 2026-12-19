package com.lunapad

import android.app.Application
import com.lunapad.data.AppDatabase
import com.lunapad.data.NoteRepository
import com.lunapad.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob

@OptIn(ExperimentalCoroutinesApi::class)
class LunapadApp : Application() {
    /** Outlives any screen, so saves are never lost. Single-threaded so writes stay in order. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    /** Every local change asks for a sync soon (it does nothing unless signed in). */
    val repository: NoteRepository by lazy { NoteRepository(database.notes()) { sync.schedule() } }
    val sync: SyncManager by lazy { SyncManager(this, database, CoroutineScope(SupervisorJob() + Dispatchers.IO)) }
}
