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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import com.lunapad.ui.BootScreen
import com.lunapad.ui.theme.Appearance
import com.lunapad.ui.theme.LunaTheme

class MainActivity : ComponentActivity() {
    private val listVm: ListViewModel by viewModels()
    private val newNoteTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && intent?.action == ACTION_NEW_NOTE) newNoteTick.intValue++

        // The start-up screen is for a cold launch only, not for the quick "new note" shortcut.
        val boot = savedInstanceState == null && intent?.action != ACTION_NEW_NOTE

        setContent {
            var appearance by remember { mutableStateOf(Appearance.load(this)) }
            var booting by rememberSaveable { mutableStateOf(boot && appearance.bootScreen) }
            val c = appearance.scheme.colors
            // editing = uuid of the open note; isNew = it hasn't been saved yet.
            var editing by rememberSaveable { mutableStateOf<String?>(null) }
            var isNew by rememberSaveable { mutableStateOf(false) }
            SideEffect {
                // Status bar icons sit on the title bar (dark text on Silver). The nav bar sits on the taskbar
                // in the list, and on the window body in the editor.
                fun style(dark: Boolean) = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                val navDark = booting || if (editing == null) c.statusBarDark else c.dark
                enableEdgeToEdge(statusBarStyle = style(c.statusBarDark || booting), navigationBarStyle = style(navDark))
            }
            LunaTheme(appearance.scheme) {
                val tick = newNoteTick.intValue
                LaunchedEffect(tick) { if (tick > 0) { editing = NoteRepository.newId(); isNew = true } }

                val id = editing
                if (id == null) {
                    ListScreen(
                        listVm,
                        appearance = appearance,
                        onPreviewAppearance = { appearance = it },
                        onSaveAppearance = { appearance = it; Appearance.save(this@MainActivity, it) },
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
                AnimatedVisibility(booting, enter = EnterTransition.None, exit = fadeOut(tween(250))) {
                    BootScreen { booting = false }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as LunapadApp).sync.syncNow()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_NEW_NOTE) newNoteTick.intValue++
    }

    companion object { const val ACTION_NEW_NOTE = "com.lunapad.NEW_NOTE" }
}
