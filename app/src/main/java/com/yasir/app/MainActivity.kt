package com.yasir.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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

val BgDark       = Color(0xFF0B0D14)
val SurfaceDark  = Color(0xFF141724)
val BorderSubtle = Color(0xFF262B40)
val TextPrimary  = Color(0xFFF3F4F8)
val TextMuted    = Color(0xFF8A91AB)
val AccentGrad1  = Color(0xFF7B61FF)
val AccentGrad2  = Color(0xFF00D2FF)

val NoteColors = listOf(
    0xFF7B61FF,
    0xFF00C2FF,
    0xFFFF5E84,
    0xFF00D68F,
    0xFFFFB020,
    0xFFB46CFF
)

val Categories = listOf("All", "Pinned", "Personal", "Work", "Ideas")

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val category: String = "Personal",
    val colorHex: Long = NoteColors[0],
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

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
        Column(modifier = Modifier.fillMaxSize()) {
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

            // 1. Smoothly scrolling category chips with edge-to-edge padding & no clipped labels
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(Categories) { cat ->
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
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                // 2. Generous bottom clearance so the floating + button never overlaps the last note
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 116.dp),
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
                                modifier = Modifier.animateItem(),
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
                                modifier = Modifier.animateItem(),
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
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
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

        // 3. Subtle slide + fade animation when opening and saving notes
        AnimatedVisibility(
            visible = activeNote != null,
            enter = fadeIn(animationSpec = tween(220)) +
                    slideInVertically(
                        animationSpec = tween(240),
                        initialOffsetY = { it / 8 }
                    ),
            exit = fadeOut(animationSpec = tween(180)) +
                   slideOutVertically(
                       animationSpec = tween(200),
                       targetOffsetY = { it / 8 }
                   )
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

@Composable
fun NoteCard(
    note: Note,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val accent = Color(note.colorHex)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, if (note.isPinned) accent.copy(alpha = 0.5f) else BorderSubtle)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = note.title.ifBlank { "Untitled Note" },
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (note.isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = "Pin",
                        tint = if (note.isPinned) accent else TextMuted.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onTogglePin() }
                    )
                }

                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note.content,
                        color = TextMuted,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = note.category,
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = formatTime(note.updatedAt),
                        color = TextMuted.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun NoteEditorScreen(
    note: Note,
    isNew: Boolean,
    onBack: () -> Unit,
    onSave: (Note) -> Unit,
    onDelete: (Note) -> Unit
) {
    var title by remember { mutableStateOf(note.title) }
    var content by remember { mutableStateOf(note.content) }
    var category by remember { mutableStateOf(note.category) }
    var colorHex by remember { mutableStateOf(note.colorHex) }
    var isPinned by remember { mutableStateOf(note.isPinned) }

    val wordCount = content.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    BackHandler {
        onSave(note.copy(title = title, content = content, category = category, colorHex = colorHex, isPinned = isPinned))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceDark)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { isPinned = !isPinned },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceDark)
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = "Pin",
                        tint = if (isPinned) Color(colorHex) else TextMuted
                    )
                }

                if (!isNew) {
                    IconButton(
                        onClick = { onDelete(note) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF2B1620))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5E84))
                    }
                }

                IconButton(
                    onClick = {
                        onSave(
                            note.copy(
                                title = title,
                                content = content,
                                category = category,
                                colorHex = colorHex,
                                isPinned = isPinned
                            )
                        )
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(AccentGrad1, AccentGrad2)))
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Save", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NoteColors.forEach { hex ->
                val selected = colorHex == hex
                Box(
                    modifier = Modifier
                        .size(if (selected) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            if (selected) 2.dp else 0.dp,
                            Color.White,
                            CircleShape
                        )
                        .clickable { colorHex = hex }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Personal", "Work", "Ideas").forEach { cat ->
                val selected = category == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color(colorHex).copy(alpha = 0.22f) else SurfaceDark)
                        .border(1.dp, if (selected) Color(colorHex) else BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { category = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (selected) Color(colorHex) else TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            if (title.isEmpty()) {
                Text(
                    text = "Title",
                    color = TextMuted.copy(alpha = 0.5f),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                ),
                cursorBrush = SolidColor(Color(colorHex)),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${formatTime(note.updatedAt)}  •$wordCount words",
            color = TextMuted.copy(alpha = 0.7f),
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            if (content.isEmpty()) {
                Text(
                    text = "Start writing your note...",
                    color = TextMuted.copy(alpha = 0.45f),
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                )
            }
            BasicTextField(
                value = content,
                onValueChange = { content = it },
                textStyle = TextStyle(
                    color = TextPrimary.copy(alpha = 0.92f),
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                cursorBrush = SolidColor(Color(colorHex)),
                modifier = Modifier.fillMaxSize().defaultMinSize(minHeight = 300.dp)
            )
        }
    }
}
