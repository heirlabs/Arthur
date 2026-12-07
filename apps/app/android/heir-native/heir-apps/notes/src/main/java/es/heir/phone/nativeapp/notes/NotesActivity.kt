package es.heir.phone.nativeapp.notes

import es.heir.phone.nativeapp.common.ipc.HeirAgentTransport
import es.heir.phone.nativeapp.common.ipc.HeirAgentTransportFactory
import es.heir.phone.nativeapp.common.ipc.HeirContextPublisher
import es.heir.phone.nativeapp.common.ipc.HeirNativeAgentOpenActivity
import es.heir.phone.nativeapp.common.screen.ScreenActionActivity
import es.heir.phone.nativeapp.common.theme.HeirAppTheme
import es.heir.phone.nativeapp.common.theme.enableHeirEdgeToEdge
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class NotesActivity : ScreenActionActivity<NotesScreenFrame>() {
    private data class Placement(val noteId: String?, val coordinates: LayoutCoordinates)

    private lateinit var transport: HeirAgentTransport
    private lateinit var contextPublisher: HeirContextPublisher
    private lateinit var database: HeirNotesDatabase
    private lateinit var store: NotesStore
    private var isActivityResumed by mutableStateOf(false)
    private var displayedNotes: NotesUiState? = null
    private val placedControls = mutableMapOf<NotesScreenControl, Placement>()
    private val screenFrames = NotesScreenFrames()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableHeirEdgeToEdge()

        transport = HeirAgentTransportFactory.create(applicationContext)
        contextPublisher = HeirContextPublisher.create(applicationContext, "notes")
        database = HeirNotesDatabase(applicationContext)
        store = NotesStore(
            transport = transport,
            persistence = SqliteNotesPersistence(database),
        )
        handleIncomingIntent(intent)

        setContent {
            HeirAppTheme {
                val uiState = store.uiState.collectAsState().value
                val contextSnapshot = remember(uiState) { NotesContextBuilder.fromState(uiState) }

                LaunchedEffect(isActivityResumed, contextSnapshot) {
                    if (isActivityResumed) {
                        contextPublisher.publish(contextSnapshot)
                    }
                }

                BackHandler(enabled = uiState.editingNoteId != null) {
                    store.closeEditor()
                }

                NotesScreen(
                    uiState = uiState,
                    onSearchChange = store::updateSearch,
                    onToggleLayoutMode = store::toggleLayoutMode,
                    onOpenNote = store::openNote,
                    onCreateNote = { store.createNote() },
                    onCloseEditor = store::closeEditor,
                    onEditorMenuChange = store::setEditorMenuOpen,
                    onControlPlaced = ::controlPlaced,
                    onCoverChanged = ::coverChanged,
                    onUpdateTitle = store::updateNoteTitle,
                    onUpdateBody = store::updateNoteBody,
                    onTogglePin = store::togglePin,
                    onSetTint = store::setNoteTint,
                    onToggleChecklistItem = store::toggleChecklistItem,
                    onAddChecklistItem = { noteId -> store.addChecklistItem(noteId) },
                    onUpdateChecklistItemText = store::updateChecklistItemText,
                    onRemoveChecklistItem = store::removeChecklistItem,
                    onClearCompletedChecklist = store::clearCompletedChecklistItems,
                    onAddToChecklist = store::addToChecklist,
                    onDeleteNote = store::deleteNote,
                    onUndoDelete = store::undoDelete,
                    onDismissUndoDelete = store::dismissUndoDelete,
                    onAskHeir = { noteId ->
                        lifecycleScope.launch { store.askHeirAboutNote(noteId) }
                    },
                    onDismissHeirAnalysis = store::dismissHeirAnalysis,
                    onAppendHeirAnalysis = store::appendAnalysisToNote,
                )
                SideEffect {
                    displayedNotes = uiState
                    currentScreen()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        transport.connect()
        contextPublisher.connect()
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
    }

    override fun onPause() {
        isActivityResumed = false
        contextPublisher.clear()
        super.onPause()
    }

    override fun onStop() {
        contextPublisher.disconnect()
        transport.disconnect()
        super.onStop()
    }

    override fun onDestroy() {
        contextPublisher.close()
        database.close()
        super.onDestroy()
    }

    override fun currentScreen(): NotesScreenFrame? {
        val state = displayedNotes?.takeIf { it === store.uiState.value }
        placedControls.entries.removeAll { (control, placed) ->
            control is NotesScreenControl.ChecklistField && !placed.coordinates.isAttached
        }
        val visible = if (state == null) emptySet() else placedControls.filterValues { placed ->
            placed.noteId == state.editingNoteId && placed.coordinates.isAttached &&
                !placed.coordinates.boundsInRoot().isEmpty
        }.keys
        return screenFrames.capture(state, visible).also(::screenRendered)
    }

    override fun describeScreen(state: NotesScreenFrame) = store.notesScreenSurface(state)

    private fun controlPlaced(control: NotesScreenControl, noteId: String?, coordinates: LayoutCoordinates) {
        placedControls[control] = Placement(noteId, coordinates)
        currentScreen()
    }

    private fun coverChanged(token: Any, mounted: Boolean) {
        screenFrames.coverChanged(token, mounted)
        currentScreen()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        HeirNativeAgentOpenActivity.consumeHandoff(intent)?.let { verified ->
            NotesAgentOpenHandler.apply(store, verified)
            return
        }
        val parsed = NotesIntentParser.parse(
            action = intent.action,
            mimeType = intent.type,
            subjectExtra = intent.getStringExtra(Intent.EXTRA_SUBJECT),
            textExtra = intent.getStringExtra(Intent.EXTRA_TEXT),
            createTitleExtra = intent.getStringExtra(EXTRA_CREATE_TITLE),
            createBodyExtra = intent.getStringExtra(EXTRA_CREATE_BODY),
            useStylusMode = intent.getBooleanExtra(NotesIntentParser.EXTRA_USE_STYLUS_MODE, false),
        ) ?: return
        store.createNote(
            initialTitle = parsed.title,
            initialBody = parsed.body,
            openInEditor = parsed.openInEditor,
        )
    }

    companion object {
        const val EXTRA_CREATE_TITLE = "create_title"
        const val EXTRA_CREATE_BODY = "create_body"
    }
}
