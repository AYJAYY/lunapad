package com.lunapad

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.lunapad.data.NoteRepository
import com.lunapad.ui.editor.EditorScreen
import com.lunapad.ui.list.ListScreen
import com.lunapad.ui.list.ListViewModel
import androidx.activity.SystemBarStyle
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.isSystemInDarkTheme
import com.lunapad.ui.theme.LunaTheme
import com.lunapad.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    private val listVm: ListViewModel by viewModels()
    private val newNoteTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && intent?.action == ACTION_NEW_NOTE) newNoteTick.intValue++

        setContent {
            var mode by remember { mutableStateOf(ThemeMode.load(this)) }
            val dark = when (mode) { ThemeMode.Dark -> true; ThemeMode.Light -> false; ThemeMode.System -> isSystemInDarkTheme() }
            // Keep the status/navigation bar icons readable against the chosen theme.
            SideEffect {
                // Status bar sits on the (always dark) title bar; the nav bar on the window body.
                val nav = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT), navigationBarStyle = nav)
            }
            LunaTheme(dark = dark) {
                // editing = uuid of the open note; isNew = it hasn't been saved yet.
                var editing by rememberSaveable { mutableStateOf<String?>(null) }
                var isNew by rememberSaveable { mutableStateOf(false) }
                val tick = newNoteTick.intValue
                LaunchedEffect(tick) { if (tick > 0) { editing = NoteRepository.newId(); isNew = true } }

                val id = editing
                if (id == null) {
                    ListScreen(
                        listVm,
                        themeMode = mode,
                        onCycleTheme = { mode = mode.next(); ThemeMode.save(this@MainActivity, mode) },
                        onOpen = { editing = it; isNew = false },
                        onNew = { editing = NoteRepository.newId(); isNew = true },
                    )
                } else {
                    BackHandler { editing = null }
                    EditorScreen(
                        uuid = id, isNew = isNew,
                        onClose = { editing = null },
                        onDeleted = { listVm.lastDeleted.value = it; editing = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_NEW_NOTE) newNoteTick.intValue++
    }

    companion object { const val ACTION_NEW_NOTE = "com.lunapad.NEW_NOTE" }
}
