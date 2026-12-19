package com.lunapad.ui.list

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lunapad.LunapadApp
import com.lunapad.data.Backup
import com.lunapad.data.Note
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ListViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as LunapadApp).repository

    val query = MutableStateFlow("")
    val notes: StateFlow<List<Note>?> = query
        .flatMapLatest { repo.notes(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The most recently deleted note, offered for undo. */
    val lastDeleted = MutableStateFlow<String?>(null)

    /** One-line status shown briefly at the bottom (e.g. "Exported 12 notes"). */
    val message = MutableStateFlow<String?>(null)

    /** A failure worth an XP message box rather than a balloon. */
    val error = MutableStateFlow<String?>(null)

    fun exportTo(uri: Uri) = viewModelScope.launch {
        try {
            val notes = repo.all()
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Backup.toJson(notes).toByteArray()) }
            }
            message.value = "Exported ${notes.size} note${if (notes.size == 1) "" else "s"}"
        } catch (e: Exception) { error.value = "Lunapad couldn't save the backup file. Try a different location." }
    }

    fun importFrom(uri: Uri) = viewModelScope.launch {
        try {
            val json = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) }
            }
            val n = repo.importNotes(Backup.fromJson(json))
            message.value = "Imported $n note${if (n == 1) "" else "s"}"
        } catch (e: IllegalArgumentException) { error.value = "${e.message ?: "Not a valid backup file"}.\n\nChoose a file made with Export backup."  }
        catch (e: Exception) { error.value = "Lunapad couldn't read that file." }
    }

    fun setQuery(q: String) { query.value = q }
    fun togglePin(uuid: String) = viewModelScope.launch { repo.togglePin(uuid) }
    fun delete(uuid: String) = viewModelScope.launch { repo.delete(uuid); lastDeleted.value = uuid }
    fun undoDelete() = viewModelScope.launch { lastDeleted.value?.let { repo.restore(it) }; lastDeleted.value = null }
    fun dismissUndo() { lastDeleted.value = null }
}
