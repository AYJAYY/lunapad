package com.lunapad

import android.app.Application
import com.lunapad.data.AppDatabase
import com.lunapad.data.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob

@OptIn(ExperimentalCoroutinesApi::class)
class LunapadApp : Application() {
    /** Outlives any screen, so saves are never lost. Single-threaded so writes stay in order. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    val repository: NoteRepository by lazy { NoteRepository(AppDatabase.get(this).notes()) }
}
