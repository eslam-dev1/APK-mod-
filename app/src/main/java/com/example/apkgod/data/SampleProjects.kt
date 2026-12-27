package com.example.apkgod.data

object SampleProjects {

    fun buildNotepadWebProject(): Map<String, String> = linkedMapOf(
        "index.html" to NOTEPAD_INDEX_HTML,
        "style.css" to NOTEPAD_STYLE_CSS,
        "script.js" to NOTEPAD_SCRIPT_JS
    )

    fun buildNotepadNativeAndroidProject(): Map<String, String> = linkedMapOf(
        "app/src/main/java/com/apkgod/notepad/MainActivity.kt" to NOTEPAD_NATIVE_MAIN_ACTIVITY,
        "app/src/main/res/values/strings.xml" to """
            <resources>
                <string name="app_name">Simple Notepad</string>
            </resources>
        """.trimIndent()
    )

    private val NOTEPAD_INDEX_HTML = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <title>Simple Notepad</title>
          <link rel="stylesheet" href="style.css" />
        </head>
        <body>
          <div class="app-shell">
            <header class="topbar">
              <div class="brand">
                <div class="brand-icon">📝</div>
                <div>
                  <h1>Simple Notepad</h1>
                  <p id="notes-count">0 notes</p>
                </div>
              </div>
              <button id="new-note-btn" class="primary-btn" type="button">+ New Note</button>
            </header>

            <section class="toolbar">
              <div class="search-box">
                <span class="search-icon">🔍</span>
                <input id="search-input" type="search" placeholder="Search notes..." autocomplete="off" />
              </div>
              <div class="filter-tabs" role="tablist">
                <button class="filter-chip active" data-filter="all" type="button">All</button>
                <button class="filter-chip" data-filter="pinned" type="button">Pinned 📌</button>
              </div>
            </section>

            <main id="notes-list" class="notes-grid" aria-live="polite"></main>

            <div id="empty-state" class="empty-state hidden">
              <div class="empty-emoji">🗒️</div>
              <h2>No notes yet</h2>
              <p>Tap <strong>+ New Note</strong> to create your first note and save it automatically.</p>
            </div>
          </div>

          <div id="note-modal" class="modal-backdrop hidden" role="dialog" aria-modal="true">
            <div class="modal-card">
              <div class="modal-header">
                <h2 id="modal-title">New Note</h2>
                <button id="close-modal-btn" class="icon-btn" type="button" aria-label="Close">✕</button>
              </div>

              <input id="note-title-input" type="text" placeholder="Note title..." maxlength="80" />
              <textarea id="note-body-input" rows="6" placeholder="Write your note here..."></textarea>

              <div class="modal-options">
                <div class="color-picker" id="color-picker">
                  <button type="button" class="color-dot selected" data-color="amber" aria-label="Amber"></button>
                  <button type="button" class="color-dot" data-color="sky" aria-label="Sky"></button>
                  <button type="button" class="color-dot" data-color="mint" aria-label="Mint"></button>
                  <button type="button" class="color-dot" data-color="rose" aria-label="Rose"></button>
                </div>
                <label class="pin-toggle">
                  <input id="note-pin-input" type="checkbox" />
                  <span>Pin 📌</span>
                </label>
              </div>

              <div class="modal-footer">
                <span id="char-counter" class="char-counter">0 chars</span>
                <div class="modal-actions">
                  <button id="cancel-note-btn" class="ghost-btn" type="button">Cancel</button>
                  <button id="save-note-btn" class="primary-btn" type="button">Save</button>
                </div>
              </div>
            </div>
          </div>

          <script src="script.js"></script>
        </body>
        </html>
    """.trimIndent()

    private val NOTEPAD_STYLE_CSS = """
        :root {
          --bg: #0f172a;
          --surface: #1e293b;
          --surface-2: #273449;
          --text: #f8fafc;
          --muted: #94a3b8;
          --primary: #38bdf8;
          --primary-dark: #0284c7;
          --border: rgba(148, 163, 184, 0.2);
          --amber: #f59e0b;
          --sky: #38bdf8;
          --mint: #10b981;
          --rose: #fb7185;
        }

        * { box-sizing: border-box; margin: 0; padding: 0; }

        body {
          font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
          background: radial-gradient(circle at top right, #1e293b, var(--bg) 60%);
          color: var(--text);
          min-height: 100vh;
          padding: 16px;
        }

        .app-shell {
          max-width: 720px;
          margin: 0 auto;
          display: flex;
          flex-direction: column;
          gap: 14px;
        }

        .topbar {
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 12px;
          background: rgba(30, 41, 59, 0.85);
          border: 1px solid var(--border);
          border-radius: 16px;
          padding: 14px 16px;
          backdrop-filter: blur(8px);
        }

        .brand {
          display: flex;
          align-items: center;
          gap: 10px;
        }

        .brand-icon {
          width: 40px;
          height: 40px;
          border-radius: 12px;
          background: rgba(56, 189, 248, 0.16);
          display: grid;
          place-items: center;
          font-size: 20px;
        }

        .brand h1 { font-size: 18px; font-weight: 700; }
        .brand p { font-size: 12px; color: var(--muted); }

        .primary-btn {
          background: linear-gradient(135deg, var(--primary), var(--primary-dark));
          color: #082f49;
          border: none;
          border-radius: 12px;
          padding: 10px 14px;
          font-size: 13px;
          font-weight: 700;
          cursor: pointer;
          min-height: 44px;
        }

        .ghost-btn {
          background: transparent;
          color: var(--muted);
          border: 1px solid var(--border);
          border-radius: 12px;
          padding: 10px 14px;
          font-size: 13px;
          cursor: pointer;
          min-height: 44px;
        }

        .toolbar {
          display: flex;
          flex-direction: column;
          gap: 10px;
        }

        .search-box {
          display: flex;
          align-items: center;
          gap: 8px;
          background: var(--surface);
          border: 1px solid var(--border);
          border-radius: 12px;
          padding: 0 12px;
        }

        .search-box input {
          width: 100%;
          border: none;
          background: transparent;
          color: var(--text);
          padding: 12px 0;
          font-size: 14px;
          outline: none;
        }

        .filter-tabs { display: flex; gap: 8px; }

        .filter-chip {
          background: var(--surface);
          color: var(--muted);
          border: 1px solid var(--border);
          border-radius: 999px;
          padding: 6px 14px;
          font-size: 12.5px;
          font-weight: 600;
          cursor: pointer;
        }

        .filter-chip.active {
          background: rgba(56, 189, 248, 0.18);
          color: var(--primary);
          border-color: var(--primary);
        }

        .notes-grid {
          display: grid;
          grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
          gap: 12px;
        }

        .note-card {
          background: var(--surface);
          border: 1px solid var(--border);
          border-top: 4px solid var(--amber);
          border-radius: 14px;
          padding: 14px;
          display: flex;
          flex-direction: column;
          gap: 8px;
          transition: transform 0.15s ease;
        }

        .note-card[data-color="amber"] { border-top-color: var(--amber); }
        .note-card[data-color="sky"] { border-top-color: var(--sky); }
        .note-card[data-color="mint"] { border-top-color: var(--mint); }
        .note-card[data-color="rose"] { border-top-color: var(--rose); }

        .note-head {
          display: flex;
          justify-content: space-between;
          align-items: flex-start;
          gap: 8px;
        }

        .note-title { font-size: 15px; font-weight: 700; word-break: break-word; }
        .note-body { font-size: 13.5px; color: #cbd5e1; line-height: 1.5; white-space: pre-wrap; word-break: break-word; }

        .note-foot {
          display: flex;
          justify-content: space-between;
          align-items: center;
          margin-top: auto;
          padding-top: 8px;
          border-top: 1px solid var(--border);
          font-size: 11px;
          color: var(--muted);
        }

        .note-actions { display: flex; gap: 6px; }

        .icon-btn {
          background: var(--surface-2);
          color: var(--text);
          border: none;
          border-radius: 8px;
          padding: 6px 8px;
          cursor: pointer;
          font-size: 12px;
        }

        .empty-state {
          text-align: center;
          padding: 44px 20px;
          background: var(--surface);
          border: 1px dashed var(--border);
          border-radius: 16px;
        }
        .empty-emoji { font-size: 38px; margin-bottom: 8px; }
        .empty-state p { color: var(--muted); font-size: 13px; margin-top: 6px; }
        .hidden { display: none !important; }

        .modal-backdrop {
          position: fixed;
          inset: 0;
          background: rgba(2, 6, 23, 0.72);
          display: grid;
          place-items: center;
          padding: 16px;
          z-index: 20;
        }

        .modal-card {
          width: 100%;
          max-width: 440px;
          background: var(--surface);
          border: 1px solid var(--border);
          border-radius: 18px;
          padding: 16px;
          display: flex;
          flex-direction: column;
          gap: 12px;
        }

        .modal-header { display: flex; justify-content: space-between; align-items: center; }

        .modal-card input[type="text"],
        .modal-card textarea {
          width: 100%;
          background: var(--bg);
          border: 1px solid var(--border);
          border-radius: 12px;
          color: var(--text);
          padding: 10px 12px;
          font-size: 14px;
          font-family: inherit;
          outline: none;
        }

        .modal-options { display: flex; justify-content: space-between; align-items: center; }
        .color-picker { display: flex; gap: 8px; }
        .color-dot {
          width: 24px;
          height: 24px;
          border-radius: 50%;
          border: 2px solid transparent;
          cursor: pointer;
        }
        .color-dot[data-color="amber"] { background: var(--amber); }
        .color-dot[data-color="sky"] { background: var(--sky); }
        .color-dot[data-color="mint"] { background: var(--mint); }
        .color-dot[data-color="rose"] { background: var(--rose); }
        .color-dot.selected { border-color: #fff; transform: scale(1.12); }

        .pin-toggle { display: flex; align-items: center; gap: 6px; font-size: 13px; cursor: pointer; }
        .modal-footer { display: flex; justify-content: space-between; align-items: center; }
        .modal-actions { display: flex; gap: 8px; }
        .char-counter { font-size: 12px; color: var(--muted); }
    """.trimIndent()

    private val NOTEPAD_SCRIPT_JS = """
        const STORAGE_KEY = 'apkgod_simple_notes_v1';

        const listEl = document.getElementById('notes-list');
        const emptyEl = document.getElementById('empty-state');
        const countEl = document.getElementById('notes-count');
        const searchInput = document.getElementById('search-input');
        const modalEl = document.getElementById('note-modal');
        const modalTitleEl = document.getElementById('modal-title');
        const titleInput = document.getElementById('note-title-input');
        const bodyInput = document.getElementById('note-body-input');
        const pinInput = document.getElementById('note-pin-input');
        const charCounter = document.getElementById('char-counter');

        let notes = loadNotes();
        let activeFilter = 'all';
        let editingId = null;
        let selectedColor = 'amber';

        function loadNotes() {
          try {
            const raw = localStorage.getItem(STORAGE_KEY);
            if (raw) return JSON.parse(raw);
          } catch (_) {}
          return [
            {
              id: Date.now(),
              title: 'Welcome to Simple Notepad',
              body: 'Create new notes, pin important items, and search instantly. Everything is saved automatically.',
              color: 'sky',
              pinned: true,
              updatedAt: new Date().toLocaleDateString()
            }
          ];
        }

        function persistNotes() {
          try {
            localStorage.setItem(STORAGE_KEY, JSON.stringify(notes));
          } catch (_) {}
        }

        function escapeHtml(text) {
          return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;');
        }

        function render() {
          const query = searchInput.value.trim().toLowerCase();
          const filtered = notes
            .filter(n => activeFilter === 'all' || n.pinned)
            .filter(n => !query || n.title.toLowerCase().includes(query) || n.body.toLowerCase().includes(query))
            .sort((a, b) => Number(b.pinned) - Number(a.pinned) || b.id - a.id);

          countEl.textContent = notes.length + (notes.length === 1 ? ' note' : ' notes');
          listEl.innerHTML = '';

          if (filtered.length === 0) {
            emptyEl.classList.remove('hidden');
            return;
          }
          emptyEl.classList.add('hidden');

          filtered.forEach(note => {
            const card = document.createElement('article');
            card.className = 'note-card';
            card.dataset.color = note.color || 'amber';
            card.innerHTML =
              '<div class="note-head">' +
                '<div class="note-title">' + escapeHtml(note.title || 'Untitled') + '</div>' +
                '<button class="icon-btn" data-action="pin" title="Pin">' + (note.pinned ? '📌' : '📍') + '</button>' +
              '</div>' +
              '<div class="note-body">' + escapeHtml(note.body) + '</div>' +
              '<div class="note-foot">' +
                '<span>' + escapeHtml(note.updatedAt || '') + '</span>' +
                '<div class="note-actions">' +
                  '<button class="icon-btn" data-action="edit">Edit</button>' +
                  '<button class="icon-btn" data-action="delete">Delete</button>' +
                '</div>' +
              '</div>';

            card.querySelector('[data-action="pin"]').onclick = () => {
              note.pinned = !note.pinned;
              persistNotes();
              render();
            };
            card.querySelector('[data-action="edit"]').onclick = () => openModal(note);
            card.querySelector('[data-action="delete"]').onclick = () => {
              notes = notes.filter(item => item.id !== note.id);
              persistNotes();
              render();
            };
            listEl.appendChild(card);
          });
        }

        function openModal(note = null) {
          editingId = note ? note.id : null;
          modalTitleEl.textContent = note ? 'Edit Note' : 'New Note';
          titleInput.value = note ? note.title : '';
          bodyInput.value = note ? note.body : '';
          pinInput.checked = note ? Boolean(note.pinned) : false;
          selectedColor = note?.color || 'amber';
          updateColorDots();
          updateCharCount();
          modalEl.classList.remove('hidden');
          titleInput.focus();
        }

        function closeModal() {
          modalEl.classList.add('hidden');
          editingId = null;
        }

        function updateColorDots() {
          document.querySelectorAll('.color-dot').forEach(dot => {
            dot.classList.toggle('selected', dot.dataset.color === selectedColor);
          });
        }

        function updateCharCount() {
          charCounter.textContent = bodyInput.value.length + ' chars';
        }

        document.getElementById('new-note-btn').onclick = () => openModal();
        document.getElementById('close-modal-btn').onclick = closeModal;
        document.getElementById('cancel-note-btn').onclick = closeModal;

        document.querySelectorAll('.color-dot').forEach(dot => {
          dot.onclick = () => {
            selectedColor = dot.dataset.color;
            updateColorDots();
          };
        });

        bodyInput.addEventListener('input', updateCharCount);
        searchInput.addEventListener('input', render);

        document.querySelectorAll('.filter-chip').forEach(chip => {
          chip.onclick = () => {
            activeFilter = chip.dataset.filter;
            document.querySelectorAll('.filter-chip').forEach(c => c.classList.toggle('active', c === chip));
            render();
          };
        });

        document.getElementById('save-note-btn').onclick = () => {
          const title = titleInput.value.trim();
          const body = bodyInput.value.trim();
          if (!title && !body) return;
          const now = new Date().toLocaleDateString();

          if (editingId) {
            notes = notes.map(n => n.id === editingId ? { ...n, title, body, color: selectedColor, pinned: pinInput.checked, updatedAt: now } : n);
          } else {
            notes.unshift({ id: Date.now(), title, body, color: selectedColor, pinned: pinInput.checked, updatedAt: now });
          }
          persistNotes();
          closeModal();
          render();
        };

        render();
    """.trimIndent()

    private val NOTEPAD_NATIVE_MAIN_ACTIVITY = """
        package com.apkgod.notepad

        import android.content.Context
        import android.os.Bundle
        import androidx.activity.ComponentActivity
        import androidx.activity.compose.setContent
        import androidx.activity.enableEdgeToEdge
        import androidx.compose.foundation.BorderStroke
        import androidx.compose.foundation.background
        import androidx.compose.foundation.clickable
        import androidx.compose.foundation.isSystemInDarkTheme
        import androidx.compose.foundation.layout.Arrangement
        import androidx.compose.foundation.layout.Box
        import androidx.compose.foundation.layout.Column
        import androidx.compose.foundation.layout.PaddingValues
        import androidx.compose.foundation.layout.Row
        import androidx.compose.foundation.layout.Spacer
        import androidx.compose.foundation.layout.fillMaxSize
        import androidx.compose.foundation.layout.fillMaxWidth
        import androidx.compose.foundation.layout.height
        import androidx.compose.foundation.layout.padding
        import androidx.compose.foundation.layout.size
        import androidx.compose.foundation.layout.width
        import androidx.compose.foundation.lazy.LazyColumn
        import androidx.compose.foundation.lazy.items
        import androidx.compose.foundation.shape.CircleShape
        import androidx.compose.foundation.shape.RoundedCornerShape
        import androidx.compose.material.icons.Icons
        import androidx.compose.material.icons.filled.Add
        import androidx.compose.material.icons.filled.Close
        import androidx.compose.material.icons.filled.Delete
        import androidx.compose.material.icons.filled.Description
        import androidx.compose.material.icons.filled.Edit
        import androidx.compose.material.icons.filled.PushPin
        import androidx.compose.material.icons.filled.Search
        import androidx.compose.material3.AlertDialog
        import androidx.compose.material3.Button
        import androidx.compose.material3.Card
        import androidx.compose.material3.CardDefaults
        import androidx.compose.material3.ExperimentalMaterial3Api
        import androidx.compose.material3.FilterChip
        import androidx.compose.material3.FloatingActionButton
        import androidx.compose.material3.Icon
        import androidx.compose.material3.IconButton
        import androidx.compose.material3.MaterialTheme
        import androidx.compose.material3.OutlinedTextField
        import androidx.compose.material3.Scaffold
        import androidx.compose.material3.Surface
        import androidx.compose.material3.Switch
        import androidx.compose.material3.Text
        import androidx.compose.material3.TextButton
        import androidx.compose.material3.TopAppBar
        import androidx.compose.material3.darkColorScheme
        import androidx.compose.material3.lightColorScheme
        import androidx.compose.runtime.Composable
        import androidx.compose.runtime.getValue
        import androidx.compose.runtime.mutableIntStateOf
        import androidx.compose.runtime.mutableStateOf
        import androidx.compose.runtime.remember
        import androidx.compose.runtime.setValue
        import androidx.compose.ui.Alignment
        import androidx.compose.ui.Modifier
        import androidx.compose.ui.draw.clip
        import androidx.compose.ui.graphics.Color
        import androidx.compose.ui.platform.LocalContext
        import androidx.compose.ui.text.font.FontWeight
        import androidx.compose.ui.text.style.TextOverflow
        import androidx.compose.ui.unit.dp
        import org.json.JSONArray
        import org.json.JSONObject
        import java.text.SimpleDateFormat
        import java.util.Date
        import java.util.Locale

        data class NoteItem(
            val id: Long,
            val title: String,
            val body: String,
            val colorIndex: Int = 0,
            val isPinned: Boolean = false,
            val updatedAt: String = ""
        )

        private val NOTE_ACCENTS = listOf(
            Color(0xFFF59E0B),
            Color(0xFF38BDF8),
            Color(0xFF10B981),
            Color(0xFFFB7185)
        )

        private object NotesStore {
            private const val PREF_NAME = "simple_notepad_prefs"
            private const val KEY_NOTES = "notes_json"

            fun load(context: Context): List<NoteItem> {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val raw = prefs.getString(KEY_NOTES, null)
                if (raw.isNullOrBlank()) {
                    return listOf(
                        NoteItem(
                            id = System.currentTimeMillis(),
                            title = "Welcome to Simple Notepad",
                            body = "Tap + to add a new note, tap the pin icon to keep important notes on top, or tap any note to edit.",
                            colorIndex = 1,
                            isPinned = true,
                            updatedAt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                        )
                    )
                }
                return runCatching {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            add(
                                NoteItem(
                                    id = o.optLong("id", i.toLong()),
                                    title = o.optString("title"),
                                    body = o.optString("body"),
                                    colorIndex = o.optInt("colorIndex", 0),
                                    isPinned = o.optBoolean("isPinned", false),
                                    updatedAt = o.optString("updatedAt")
                                )
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }

            fun save(context: Context, notes: List<NoteItem>) {
                val arr = JSONArray()
                notes.forEach { note ->
                    arr.put(
                        JSONObject().apply {
                            put("id", note.id)
                            put("title", note.title)
                            put("body", note.body)
                            put("colorIndex", note.colorIndex)
                            put("isPinned", note.isPinned)
                            put("updatedAt", note.updatedAt)
                        }
                    )
                }
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_NOTES, arr.toString())
                    .apply()
            }
        }

        class MainActivity : ComponentActivity() {
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                enableEdgeToEdge()
                setContent {
                    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
                    MaterialTheme(colorScheme = colors) {
                        NotepadScreen()
                    }
                }
            }
        }

        @OptIn(ExperimentalMaterial3Api::class)
        @Composable
        fun NotepadScreen() {
            val context = LocalContext.current
            var notes by remember { mutableStateOf(NotesStore.load(context)) }
            var searchQuery by remember { mutableStateOf("") }
            var showPinnedOnly by remember { mutableStateOf(false) }
            var editorNote by remember { mutableStateOf<NoteItem?>(null) }
            var showEditor by remember { mutableStateOf(false) }

            val visibleNotes = remember(notes, searchQuery, showPinnedOnly) {
                val q = searchQuery.trim().lowercase(Locale.getDefault())
                notes
                    .filter { !showPinnedOnly || it.isPinned }
                    .filter { q.isEmpty() || it.title.lowercase(Locale.getDefault()).contains(q) || it.body.lowercase(Locale.getDefault()).contains(q) }
                    .sortedWith(compareByDescending<NoteItem> { it.isPinned }.thenByDescending { it.id })
            }

            fun updateNotes(next: List<NoteItem>) {
                notes = next
                NotesStore.save(context, next)
            }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("Simple Notepad", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${'$'}{notes.size} notes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            editorNote = null
                            showEditor = true
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add note")
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search notes...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showPinnedOnly,
                            onClick = { showPinnedOnly = false },
                            label = { Text("All (${'$'}{notes.size})") }
                        )
                        FilterChip(
                            selected = showPinnedOnly,
                            onClick = { showPinnedOnly = true },
                            label = { Text("Pinned (${'$'}{notes.count { it.isPinned }})") }
                        )
                    }

                    if (visibleNotes.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No notes yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap + to create your first note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleNotes, key = { it.id }) { note ->
                                val accent = NOTE_ACCENTS[note.colorIndex.coerceIn(0, NOTE_ACCENTS.lastIndex)]
                                Card(
                                    onClick = {
                                        editorNote = note
                                        showEditor = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(accent)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = note.title.ifBlank { "Untitled Note" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    updateNotes(notes.map { if (it.id == note.id) it.copy(isPinned = !it.isPinned) else it })
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PushPin,
                                                    contentDescription = "Pin note",
                                                    tint = if (note.isPinned) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    updateNotes(notes.filterNot { it.id == note.id })
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete note",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        if (note.body.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = note.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (note.updatedAt.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = note.updatedAt,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showEditor) {
                NoteEditorDialog(
                    initial = editorNote,
                    onDismiss = { showEditor = false },
                    onSave = { title, body, colorIndex, isPinned ->
                        val now = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                        val existing = editorNote
                        val next = if (existing == null) {
                            listOf(
                                NoteItem(
                                    id = System.currentTimeMillis(),
                                    title = title,
                                    body = body,
                                    colorIndex = colorIndex,
                                    isPinned = isPinned,
                                    updatedAt = now
                                )
                            ) + notes
                        } else {
                            notes.map {
                                if (it.id == existing.id) {
                                    it.copy(title = title, body = body, colorIndex = colorIndex, isPinned = isPinned, updatedAt = now)
                                } else it
                            }
                        }
                        updateNotes(next)
                        showEditor = false
                    }
                )
            }
        }

        @Composable
        private fun NoteEditorDialog(
            initial: NoteItem?,
            onDismiss: () -> Unit,
            onSave: (title: String, body: String, colorIndex: Int, isPinned: Boolean) -> Unit
        ) {
            var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
            var body by remember(initial) { mutableStateOf(initial?.body.orEmpty()) }
            var colorIndex by remember(initial) { mutableIntStateOf(initial?.colorIndex ?: 0) }
            var isPinned by remember(initial) { mutableStateOf(initial?.isPinned ?: false) }

            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Text(if (initial == null) "New Note" else "Edit Note")
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("Note content") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NOTE_ACCENTS.forEachIndexed { idx, color ->
                                    Surface(
                                        shape = CircleShape,
                                        color = color,
                                        border = if (colorIndex == idx) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clickable { colorIndex = idx }
                                    ) {}
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Pin", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onSave(title.trim(), body.trim(), colorIndex, isPinned) },
                        enabled = title.isNotBlank() || body.isNotBlank()
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            )
        }
    """.trimIndent()
}
