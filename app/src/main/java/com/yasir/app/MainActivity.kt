package com.yasir.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

// ── Color Palette ─────────────────────────────────────────────────────────────
val BgDark       = Color(0xFF0B0D14)
val SurfaceDark  = Color(0xFF141724)
val SurfaceLight = Color(0xFF1C2032)
val BorderSubtle = Color(0xFF262B40)
val TextPrimary  = Color(0xFFF3F4F8)
val TextMuted    = Color(0xFF8A91AB)
val AccentGrad1  = Color(0xFF7B61FF)
val AccentGrad2  = Color(0xFF00D2FF)

val NoteColors = listOf(
    0xFF7B61FF, // Violet
    0xFF00C2FF, // Cyan
    0xFFFF5E84, // Coral
    0xFF00D68F, // Emerald
    0xFFFFB020, // Amber
    0xFFB46CFF  // Lavender
)

val Categories = listOf("All", "Pinned", "Personal", "Work", "Ideas")

// ── Data Model ────────────────────────────────────────────────────────────────
data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val category: String = "Personal",
    val colorHex: Long = NoteColors[0],
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

// ── Local Storage (Offline Persistence) ───────────────────────────────────────
object NoteStorage {
    private const val PREF_NAME = "yasir_notes_prefs"
    private const val KEY_NOTES = "notes_json"

    fun saveNotes(context: Context, notes: List<Note>) {
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("content", n.content)
                put("category", n.category)
                put("colorHex", n.colorHex)
                put("isPinned", n.isPinned)
                put("updatedAt", n.updatedAt)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_NOTES, arr.toString()).apply()
    }

    fun loadNotes(context: Context): List<Note> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, null) ?: return defaultNotes()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Note(
                    id = o.getString("id"),
                    title = o.optString("title", ""),
                    content = o.optString("content", ""),
                    category = o.optString("category", "Personal"),
                    colorHex = o.optLong("colorHex", NoteColors[0]),
                    isPinned = o.optBoolean("isPinned", false),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            defaultNotes()
        }
    }

    private fun defaultNotes(): List<Note> = listOf(
        Note(
            title = "Welcome to Aura Notes",
            content = "A fast, distraction-free offline notes app built natively in Kotlin with Jetpack Compose.\n\n• Tap + to create a new note\n• Star any note to pin it to the top\n• Color-code and filter by category",
            category = "Personal",
            colorHex = NoteColors[0],
            isPinned = true
        ),
        Note(
            title = "Next App Ideas",
            content = "1. Upgrade PulsePlay UI widgets\n2. Native habit tracker with streak charts\n3. Custom expense manager with dark mode",
            category = "Ideas",
            colorHex = NoteColors[1],
            isPinned = false
        )
    )
}

fun formatTime(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

// ── Entry Point ───────────────────────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDark,
                    surface = SurfaceDark,
                    primary = AccentGrad1,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    AuraNotesApp()
                }
            }
        }
    }
}

// ── Root App Screen ───────────────────────────────────────────────────────────
@Composable
fun AuraNotesApp() {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(NoteStorage.loadNotes(context)) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var activeNote by remember { mutableStateOf<Note?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    fun persist(updated: List<Note>) {
        notes = updated.sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt })
        NoteStorage.saveNotes(context, notes)
    }

    val filteredNotes = notes.filter { note ->
        val matchesCategory = when (selectedCategory) {
            "All" -> true
            "Pinned" -> note.isPinned
            else -> note.category == selectedCategory
        }
        val matchesSearch = searchQuery.isBlank() ||
                note.title.contains(searchQuery, ignoreCase = true) ||
                note.content.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesSearch
    }

    val pinnedList = filteredNotes.filter { it.isPinned }
    val otherList = filteredNotes.filter { !it.isPinned }

    Box(modifier = Modifier.fillMaxSize().background(BgDark)) {
        // Main Home Screen
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Aura Notes",
                        color = TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "${notes.size} notes • Offline Vault",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(AccentGrad1, AccentGrad2))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Y",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }

            // Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search notes...", color = TextMuted, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(AccentGrad2),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Categories.forEach { cat ->
                    val selected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) Brush.linearGradient(listOf(AccentGrad1, AccentGrad2))
                                else Brush.linearGradient(listOf(SurfaceDark, SurfaceDark))
                            )
                            .border(
                                1.dp,
                                if (selected) Color.Transparent else BorderSubtle,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = cat,
                            color = if (selected) Color.White else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Notes List
            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No notes found", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Tap + to capture a thought", color = TextMuted, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pinnedList.isNotEmpty()) {
                        item {
                            Text(
                                text = "PINNED",
                                color = TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(pinnedList, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onClick = {
                                    activeNote = note
                                    isCreatingNew = false
                                },
                                onTogglePin = {
                                    persist(notes.map { if (it.id == note.id) it.copy(isPinned = !it.isPinned) else it })
                                }
                            )
                        }
                    }

                    if (otherList.isNotEmpty()) {
                        if (pinnedList.isNotEmpty()) {
                            item {
                                Text(
                                    text = "NOTES",
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                        }
                        items(otherList, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onClick = {
                                    activeNote = note
                                    isCreatingNew = false
                                },
                                onTogglePin = {
                                    persist(notes.map { if (it.id == note.id) it.copy(isPinned = !it.isPinned) else it })
                                }
                            )
                        }
                    }

                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Developed by Yasir",
                                color = TextMuted.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Gradient Floating Action Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(AccentGrad1, AccentGrad2)))
                .clickable {
                    activeNote = Note(title = "", content = "", colorHex = NoteColors.random())
                    isCreatingNew = true
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "New Note",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        // Full-Screen Note Editor Overlay
        AnimatedVisibility(
            visible = activeNote != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            activeNote?.let { note ->
                NoteEditorScreen(
                    note = note,
                    isNew = isCreatingNew,
                    onBack = { activeNote = null },
                    onSave = { updated ->
                        val cleaned = updated.copy(updatedAt = System.currentTimeMillis())
                        if (cleaned.title.isNotBlank() || cleaned.content.isNotBlank()) {
                            val exists = notes.any { it.id == cleaned.id }
                            if (exists) {
                                persist(notes.map { if (it.id == cleaned.id) cleaned else it })
                            } else {
                                persist(notes + cleaned)
                            }
                        }
                        activeNote = null
                    },
                    onDelete = { toDelete ->
                        persist(notes.filterNot { it.id == toDelete.id })
                        activeNote = null
                    }
                )
            }
        }
    }
}

// ── Individual Note Card ──────────────────────────────────────────────────────
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val accent = Color(note.colorHex)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, if (note.isPinned) accent.copy(alpha = 0.5f) else BorderSubtle)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Left Accent Strip
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                
