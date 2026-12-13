package com.b2studio.videoeditor

import android.net.Uri
import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import com.b2studio.videoeditor.editor.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import java.text.DateFormat
import java.util.Date

private val Black = Color(0xFF08080B)
private val Panel = Color(0xFF15151C)
private val Panel2 = Color(0xFF20202A)
private val Purple = Color(0xFF9B5CFF)
private val Muted = Color(0xFF9696A5)
private val White = Color(0xFFF7F5FA)

private fun persistReadPermission(context: android.content.Context, uri: Uri) {
    runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { B2StudioApp() }
    }
}

@Composable
fun B2StudioApp() {
    var page by remember { mutableStateOf("Home") }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var editingProjectId by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
            editingProjectId = UUID.randomUUID().toString()
            page = "Editor"
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple,
            background = Black,
            surface = Panel,
            onBackground = White,
            onSurface = White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Black) {
            if (page == "Editor") {
                EditorScreen(
                    videoUri = selectedVideo,
                    projectId = editingProjectId ?: UUID.randomUUID().toString(),
                    onBack = { page = "Home"; selectedVideo = null; editingProjectId = null },
                    onPickVideo = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
            } else {
                MainShell(
                    page = page,
                    onPageChange = { page = it },
                    onNewProject = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onOpenProject = { id -> editingProjectId = id; selectedVideo = null; page = "Editor" }
                )
            }
        }
    }
}

@Composable
fun MainShell(page: String, onPageChange: (String) -> Unit, onNewProject: () -> Unit, onOpenProject: (String) -> Unit) {
    Scaffold(
        containerColor = Black,
        bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = White) {
                val tabs = listOf(
                    Triple("Home", Icons.Default.Home, "Home"),
                    Triple("Projects", Icons.Default.VideoLibrary, "Projects"),
                    Triple("Create", Icons.Default.AddCircle, "Create"),
                    Triple("Templates", Icons.Default.AutoAwesomeMosaic, "Templates"),
                    Triple("Profile", Icons.Default.Person, "Profile")
                )
                tabs.forEach { (label, icon, key) ->
                    NavigationBarItem(
                        selected = page == key,
                        onClick = { if (key == "Create") onNewProject() else onPageChange(key) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Purple,
                            selectedTextColor = Purple,
                            indicatorColor = Purple.copy(alpha = .14f),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (page) {
            "Home" -> HomeScreen(Modifier.padding(padding), onNewProject, onOpenProject)
            "Projects" -> ProjectsScreen(Modifier.padding(padding), onNewProject, onOpenProject)
            "Templates" -> SimpleListScreen(Modifier.padding(padding), "Templates", "Creative starting points", listOf("Cinematic Intro", "Travel Reel", "Beat Sync", "Birthday Story"))
            else -> ProfileScreen(Modifier.padding(padding))
        }
    }
}

@Composable
fun HomeScreen(modifier: Modifier = Modifier, onNewProject: () -> Unit, onOpenProject: (String) -> Unit) {
    val context = LocalContext.current
    var recent by remember { mutableStateOf(ProjectStore.all(context).take(3)) }
    LaunchedEffect(Unit) { recent = ProjectStore.all(context).take(3) }
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Purple),
                    contentAlignment = Alignment.Center
                ) { Text("B2", color = White, fontWeight = FontWeight.Black, fontSize = 18.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("B2 STUDIO", color = White, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Make every frame count", color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = {}) { Icon(Icons.Default.NotificationsNone, "Notifications", tint = White) }
                IconButton(onClick = {}) { Icon(Icons.Default.Settings, "Settings", tint = White) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Create something\n amazing.", color = White, fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                Text("Your stories, edited your way.", color = Muted, fontSize = 14.sp)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Panel).border(1.dp, Purple.copy(alpha = .35f), RoundedCornerShape(22.dp))
                    .clickable { onNewProject() }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Purple.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, null, tint = Purple, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("New project", color = White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text("Start with videos or photos", color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
        item { SectionTitle("Quick tools", "Explore") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickTool(Icons.Default.Subtitles, "Auto captions")
                QuickTool(Icons.Default.MusicNote, "Audio")
                QuickTool(Icons.Default.Speed, "Speed")
                QuickTool(Icons.Default.FilterVintage, "Filters")
            }
        }
        item { SectionTitle("Recent projects", "See all") }
        if (recent.isEmpty()) item { EmptyProjectCard(onNewProject) }
        items(recent, key = { it.id }) { project ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).clickable { onOpenProject(project.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Movie, null, tint = Purple)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(project.name, color = White, fontWeight = FontWeight.Medium)
                    Text("Draft", color = Muted, fontSize = 11.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile("Up to 2K", "Export quality", Modifier.weight(1f))
                InfoTile("Multi-track", "Editing timeline", Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SectionTitle(title: String, action: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Text(action, color = Purple, fontSize = 12.sp)
    }
}

@Composable
fun QuickTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(
        Modifier.width(86.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(25.dp))
        Text(label, color = White, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun EmptyProjectCard(onNewProject: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.VideoFile, null, tint = Muted, modifier = Modifier.size(36.dp))
        Text("No projects yet", color = White, fontWeight = FontWeight.Medium)
        Text("Your edits will appear here.", color = Muted, fontSize = 12.sp)
        TextButton(onClick = onNewProject) { Text("Create your first project", color = Purple) }
    }
}

@Composable
fun InfoTile(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Panel).padding(14.dp)) {
        Text(title, color = Purple, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
fun ProjectsScreen(modifier: Modifier = Modifier, onNewProject: () -> Unit, onOpenProject: (String) -> Unit) {
    val context = LocalContext.current
    var records by remember { mutableStateOf(ProjectStore.all(context)) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var renameTarget by remember { mutableStateOf<ProjectRecord?>(null) }
    var renameText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { records = ProjectStore.all(context) }
    val visible = records.filter { it.name.contains(query, ignoreCase = true) && when (filter) { "Drafts" -> !it.exported; "Exported" -> it.exported; else -> true } }
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Projects", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search projects", color = Muted) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Panel2, focusedBorderColor = Purple,
                unfocusedContainerColor = Panel, focusedContainerColor = Panel
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Drafts", "Exported").forEach { item ->
                Surface(color = if (filter == item) Purple.copy(alpha = .2f) else Panel, shape = CircleShape, modifier = Modifier.clickable { filter = item }) {
                    Text(item, color = if (filter == item) Purple else Muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontSize = 12.sp)
                }
            }
        }
        if (visible.isEmpty()) EmptyProjectCard(onNewProject) else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { project ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).clickable { onOpenProject(project.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, null, tint = Purple, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(project.name, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${if (project.exported) "Exported" else "Draft"} • ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(project.updatedAt))}", color = Muted, fontSize = 11.sp)
                        }
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, null, tint = White) }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Open") }, onClick = { menuOpen = false; onOpenProject(project.id) })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; renameTarget = project; renameText = project.name })
                                DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; ProjectStore.delete(context, project.id); records = ProjectStore.all(context) })
                            }
                        }
                    }
                }
            }
        }
    }
    if (renameTarget != null) AlertDialog(onDismissRequest = { renameTarget = null }, title = { Text("Rename project") },
        text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { ProjectStore.rename(context, renameTarget!!.id, renameText); records = ProjectStore.all(context); renameTarget = null }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } })
}

@Composable
fun SimpleListScreen(modifier: Modifier, title: String, subtitle: String, rows: List<String>) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null, tint = Purple)
                Spacer(Modifier.width(12.dp))
                Text(row, color = White, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
    }
}

@Composable
fun ProfileScreen(modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Profile & Settings", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(68.dp).clip(CircleShape).background(Purple.copy(alpha = .2f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, tint = Purple, modifier = Modifier.size(34.dp))
        }
        Text("B2 Studio", color = White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        listOf("App appearance", "Default export quality", "Storage management", "Tutorials & help", "About B2 Studio").forEach {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = White, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(videoUri: Uri?, projectId: String, onBack: () -> Unit, onPickVideo: () -> Unit) {
    val video = rememberVideoState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var projectName by remember(projectId) { mutableStateOf(ProjectStore.get(context, projectId)?.name ?: "New project") }
    var renameDialog by remember { mutableStateOf(false) }
    var renameInput by remember(projectId) { mutableStateOf(projectName) }
    var zoom by remember { mutableStateOf(1f) }
    fun importClip(uri: Uri) {
        persistReadPermission(context, uri)
        scope.launch {
            val length = withContext(Dispatchers.IO) { videoLength(context, uri) }
            if (length > 0) video.addClip(uri, length)
            else Toast.makeText(context, "Video open nahi hua", Toast.LENGTH_SHORT).show()
        }
    }
    val adder = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) importClip(uri)
    }
    val addClip = { adder.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var typing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<String?>(null) }
    var reversing by remember { mutableStateOf<Int?>(null) }
    var captionDialog by remember { mutableStateOf(false) }
    var captionBusy by remember { mutableStateOf(false) }
    var captionStatus by remember { mutableStateOf("") }
    var captionLanguage by remember { mutableStateOf(captionLanguages.first()) }
    var editingCaptionId by remember { mutableStateOf<Long?>(null) }
    fun reverse() {
        val clip = video.clips.getOrNull(video.currentIndex) ?: return
        if (reversing != null) return
        video.player.pause()
        reversing = 0
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { reverseVideo(context, clip) { reversing = it } }
                val uri = Uri.fromFile(file)
                video.replaceClip(clip, uri, withContext(Dispatchers.IO) { videoLength(context, uri) })
            } catch (e: Exception) {
                Toast.makeText(context, "Reverse nahi hua: ${e.message}", Toast.LENGTH_LONG).show()
            }
            reversing = null
        }
    }
    reversing?.let { done ->
        AlertDialog(onDismissRequest = {}, title = { Text("Reverse ho raha hai $done%") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
    }
    var input by remember { mutableStateOf("") }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            persistReadPermission(context, uri)
            scope.launch {
            val ratio = withContext(Dispatchers.IO) { photo(context, uri)?.let { it.width.toFloat() / it.height } }
            if (ratio != null) video.addMedia(LayerType.Photo, uri, ratio)
            else Toast.makeText(context, "Photo open nahi hui", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            persistReadPermission(context, uri)
            scope.launch {
            val (length, ratio) = withContext(Dispatchers.IO) { videoLength(context, uri) to videoRatio(context, uri) }
            if (length > 0) video.addMedia(LayerType.Video, uri, ratio, length)
            else Toast.makeText(context, "Video open nahi hua", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { persistReadPermission(context, uri); video.setMusicTrack(uri) }
    }
    suspend fun generateCaptions() {
        if (video.clips.isEmpty()) {
            Toast.makeText(context, "Pehle video add karo", Toast.LENGTH_SHORT).show()
            return
        }
        captionBusy = true
        captionStatus = "Video ki audio decode ho rahi hai..."
        try {
            var offset = 0L
            var totalAdded = 0
            video.clips.forEachIndexed { index, clip ->
                captionStatus = "Clip ${index + 1}/${video.clips.size} ki audio transcribe ho rahi hai..."
                val transcript = kotlinx.coroutines.withTimeout(8 * 60 * 1000L) {
                    transcribeVideoAudio(context, clip.uri, captionLanguage, clip.start, clip.end, clip.length, clip.speed)
                }
                transcript.words.forEach { word ->
                    video.addCaption(word.text, offset + word.startMs, offset + word.endMs)
                }
                totalAdded += transcript.words.size
                if (!transcript.hasSourceWordTiming) captionStatus = "Clip ${index + 1}: provider ne word timestamps nahi diye; word timings estimated hain."
                offset += clip.length
            }
            if (totalAdded == 0) throw IllegalStateException("Speech recognizer ne captions nahi diye.")
            captionStatus = "$totalAdded captions add ho gaye. Text layer select karke edit/style kar sakte ho."
            Toast.makeText(context, captionStatus, Toast.LENGTH_LONG).show()
            captionDialog = false
        } catch (e: Exception) {
            captionStatus = e.message ?: "Auto captions generate nahi hue."
        } finally {
            captionBusy = false
        }
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { generateCaptions() }
        else captionStatus = "Speech recognition permission allow karni hogi."
    }
    fun requestAutoCaptions() {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            captionStatus = "Direct video transcription ke liye Android 13+ chahiye."
            captionDialog = true
        } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else scope.launch { generateCaptions() }
    }
    val addPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (renameDialog) AlertDialog(onDismissRequest = { renameDialog = false }, title = { Text("Project name") },
        text = { OutlinedTextField(value = renameInput, onValueChange = { renameInput = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { projectName = renameInput.trim().ifBlank { "New project" }; ProjectStore.save(context, projectId, projectName, video.projectJson()); renameDialog = false }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { renameDialog = false }) { Text("Cancel") } })
    if (typing) {
        AlertDialog(
            onDismissRequest = { typing = false; editingCaptionId = null },
            title = { Text(if (editingCaptionId != null) "Caption edit karo" else "Text likho") },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (input.isNotBlank()) {
                        val editingId = editingCaptionId
                        if (editingId != null) video.updateLayerText(editingId, input.trim())
                        else video.addLayer(LayerType.Text, input.trim())
                        sheet = "Text style"
                    }
                    editingCaptionId = null
                    input = ""
                    typing = false
                }) { Text(if (editingCaptionId != null) "Save" else "Add") }
            },
            dismissButton = { TextButton(onClick = { typing = false; editingCaptionId = null }) { Text("Cancel") } }
        )
    }
    if (captionDialog) {
        var languageMenu by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!captionBusy) captionDialog = false },
            title = { Text("Real Auto Captions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Video ki actual audio ko speech recognizer se text mein convert karega.", fontSize = 13.sp)
                    ExposedDropdownMenuBox(expanded = languageMenu, onExpandedChange = { languageMenu = !languageMenu }) {
                        OutlinedTextField(
                            value = captionLanguage.label, onValueChange = {}, readOnly = true,
                            label = { Text("Speech language") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = languageMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                            captionLanguages.forEach { lang ->
                                DropdownMenuItem(text = { Text(lang.label) }, onClick = { captionLanguage = lang; languageMenu = false })
                            }
                        }
                    }
                    Text("Word-by-word captions banenge. Android 14+ par provider word timestamps de to timing audio-based hogi; warna approximate timing rahegi. Hinglish mode Hindi + English auto-switch request karta hai, lekin provider aur downloaded language models par depend karta hai. Kuch providers file audio reject karke mic fallback kar sakte hain.", color = Muted, fontSize = 11.sp)
                    if (captionBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (captionStatus.isNotBlank()) Text(captionStatus, color = if (captionStatus.contains("nahi") || captionStatus.contains("chahiye")) Color(0xFFFFB86B) else Muted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !captionBusy, onClick = { requestAutoCaptions() }) { Text(if (captionBusy) "Working..." else "Generate") }
            },
            dismissButton = { TextButton(enabled = !captionBusy, onClick = { captionDialog = false }) { Text("Close") } }
        )
    }
    var exporter by remember { mutableStateOf<androidx.media3.transformer.Transformer?>(null) }
    var percent by remember { mutableStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    if (choosing) {
        ExportDialog(video.duration, onClose = { choosing = false }) { settings ->
            choosing = false
            percent = 0
            try {
                exporter = exportVideo(context, video, settings) { message ->
                    exporter = null
                    if (message?.startsWith("Saved:") == true) ProjectStore.markExported(context, projectId)
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    sheet?.let { EditorSheet(it, video) { sheet = null } }
    exporter?.let { running ->
        LaunchedEffect(running) {
            val holder = androidx.media3.transformer.ProgressHolder()
            while (true) {
                running.getProgress(holder)
                percent = holder.progress
                kotlinx.coroutines.delay(300)
            }
        }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Export ho raha hai $percent%") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { running.cancel(); exporter = null }) { Text("Cancel") } }
        )
    }
    LaunchedEffect(projectId) {
        val saved = ProjectStore.get(context, projectId)
        if (saved != null) {
            projectName = saved.name
            runCatching { video.restoreProjectJson(saved.payload) }.onFailure {
                Toast.makeText(context, "Draft restore nahi hua: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    LaunchedEffect(videoUri) { videoUri?.let { importClip(it) } }
    DisposableEffect(projectId) {
        onDispose { if (video.clips.isNotEmpty() || video.layers.isNotEmpty()) ProjectStore.save(context, projectId, projectName, video.projectJson()) }
    }
    LaunchedEffect(projectId, video.clips, video.layers, video.music, video.ratio, video.muted, video.videoVolume, video.musicVolume, video.fadeInMs, video.fadeOutMs, video.position, video.isPlaying) {
        kotlinx.coroutines.delay(1200)
        if (!video.isPlaying && (video.clips.isNotEmpty() || video.layers.isNotEmpty())) {
            ProjectStore.save(context, projectId, projectName, video.projectJson())
        }
    }
    menu?.let { name ->
        val layer = video.layers.find { it.id == video.selectedLayer }
        val items = mutableListOf<Pair<String, () -> Unit>>()
        if (name == "Text") {
            items += "+ Naya text" to { typing = true }
            if (layer?.type == LayerType.Text) items += "Font, color aur effect" to { sheet = "Text style" }
        }
        if (name == "Audio") {
            items += "+ Music jodo" to { musicPicker.launch("audio/*") }
            if (video.music != null) items += "Music hatao" to { video.setMusicTrack(null) }
            items += (if (video.muted) "Video ki awaaz chalu karo" else "Video ki awaaz band karo") to { video.toggleMute() }
        }
        if (name == "Overlay") {
            items += "+ Video jodo" to { overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
            items += "+ Photo jodo" to { addPhoto() }
            if (layer?.type == LayerType.Photo || layer?.type == LayerType.Video) {
                items += "Crop" to { sheet = "Crop" }
                items += "Filter" to { sheet = "Layer filter" }
            }
            if (layer?.type == LayerType.Video) items += "Overlay sound on/off" to { video.toggleLayerSound() }
        }
        val mine = if (name == "Text") layer?.type == LayerType.Text else layer?.type == LayerType.Photo || layer?.type == LayerType.Video
        if (name != "Audio" && mine) {
            items += "Time: kab se kab tak" to { sheet = "Time" }
            items += "Bada karo" to { video.resizeLayer(1.2f) }
            items += "Chhota karo" to { video.resizeLayer(1 / 1.2f) }
            items += "Delete" to { video.deleteLayer() }
        }
        ToolMenu(name, items) { menu = null }
    }
    fun cut(ok: Boolean) {
        if (!ok) Toast.makeText(context, "Playhead ko clip ke beech mein rakho", Toast.LENGTH_SHORT).show()
    }
    BackHandler(onBack = onBack)
    var selectedTool by remember { mutableStateOf("Edit") }
    val tools = listOf("Edit", "Audio", "Text", "Captions", "Stickers", "Overlay", "Effects", "Filters", "Canvas")
    Column(Modifier.fillMaxSize().background(Black)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = White) }
            Column(Modifier.weight(1f)) {
                Text(projectName, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.clickable { renameInput = projectName; renameDialog = true })
                Text("Auto-saved draft • ${video.ratio.label}", color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { video.undo() }, enabled = video.canUndo) { Icon(Icons.Default.Undo, null, tint = if (video.canUndo) White else Muted) }
            IconButton(onClick = { video.redo() }, enabled = video.canRedo) { Icon(Icons.Default.Redo, null, tint = if (video.canRedo) White else Muted) }
            Button(onClick = {
                if (video.clips.isNotEmpty()) {
                    video.player.pause()
                    choosing = true
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = Purple), contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text("Export", color = White, fontSize = 12.sp)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 34.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Box(
                (if (video.ratio == CanvasRatio.Portrait) Modifier.fillMaxHeight(.94f) else Modifier.fillMaxWidth()).aspectRatio(video.ratio.value).clip(RoundedCornerShape(12.dp)).background(if (video.clips.isEmpty()) Panel2 else Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (video.clips.isNotEmpty()) {
                    VideoPreview(video, Modifier.fillMaxSize())
                    LayersView(video, Modifier.fillMaxSize())
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.VideoCameraBack, null, tint = Muted, modifier = Modifier.size(44.dp))
                        Text("Preview", color = White, fontWeight = FontWeight.Medium)
                        Text("Import a clip to start editing", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatTime(video.position), color = White, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { video.togglePlay() }, enabled = video.clips.isNotEmpty()) {
                Icon(if (video.isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle, null, tint = White, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(formatTime(video.duration), color = Muted, fontSize = 11.sp)
        }
        Column(Modifier.fillMaxWidth().background(Panel).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TIMELINE", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.weight(1f).padding(horizontal = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (selectedTool == "Edit" && video.clips.isNotEmpty()) {
                        val speed = video.clips.getOrNull(video.currentIndex)?.speed ?: 1f
                        listOf<Pair<String, () -> Unit>>(
                            "Split" to { cut(video.split()) },
                            "Trim start" to { cut(video.trimStart()) },
                            "Trim end" to { cut(video.trimEnd()) },
                            "Delete" to { video.delete() },
                            "Speed ${speed}x" to { video.nextSpeed() },
                            "Reverse" to { reverse() },
                            "+ Clip" to { addClip() }
                        ).forEach { (label, action) ->
                            Text(label, color = Purple, fontSize = 11.sp, modifier = Modifier.clickable { action() })
                        }
                    }
                    val clip = video.clips.getOrNull(video.currentIndex)
                    @Composable
                    fun option(label: String, selected: Boolean, action: () -> Unit) {
                        Text(label, color = if (selected) Purple else White, fontSize = 11.sp, modifier = Modifier.clickable { action() })
                    }
                    if (selectedTool in listOf("Filters", "Effects", "Stickers") && clip != null) {
                        option("Open $selectedTool ▲", true) { sheet = selectedTool }
                    }
                    if (selectedTool == "Canvas") {
                        CanvasRatio.values().forEach { option(it.label, video.ratio == it) { video.ratio = it } }
                    }
                    if (video.clips.isNotEmpty()) {
                        if (selectedTool == "Text") option("+ Text", false) { typing = true }
                        if (selectedTool == "Overlay") {
                            option("+ Video", true) { overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                            option("+ Photo", true) { addPhoto() }
                            val type = video.layers.find { it.id == video.selectedLayer }?.type
                            if (type == LayerType.Video) {
                                val off = video.layers.find { it.id == video.selectedLayer }?.muted == true
                                option(if (off) "Overlay sound: Off" else "Overlay sound: On", off) { video.toggleLayerSound() }
                            }
                            if (type == LayerType.Photo || type == LayerType.Video) {
                                option("Crop", false) { sheet = "Crop" }
                                option("Filter", false) { sheet = "Layer filter" }
                            }
                        }
                        if (selectedTool in listOf("Text", "Stickers", "Overlay") && video.selectedLayer != null) {
                            option("Bigger", false) { video.resizeLayer(1.2f) }
                            option("Smaller", false) { video.resizeLayer(1 / 1.2f) }
                            if (video.layers.find { it.id == video.selectedLayer }?.type == LayerType.Text) {
                                option("Edit caption/text", true) {
                                    val layer = video.layers.find { it.id == video.selectedLayer }
                                    if (layer != null) { editingCaptionId = layer.id; input = layer.text; typing = true }
                                }
                                option("Style (Font/Color)", true) { sheet = "Text style" }
                            }
                            option("Time", false) { sheet = "Time" }
                            option("Delete", false) { video.deleteLayer() }
                        }
                        if (selectedTool == "Audio") {
                            option("+ Music", false) { musicPicker.launch("audio/*") }
                            if (video.music != null) option("Remove music", false) { video.setMusicTrack(null) }
                            option(if (video.muted) "Video sound: Off" else "Video sound: On", video.muted) { video.toggleMute() }
                        }
                    }
                }
                Row {
                    Icon(Icons.Default.Remove, "Zoom out", tint = Muted, modifier = Modifier.clickable { zoom = (zoom / 2).coerceAtLeast(1f) })
                    Icon(Icons.Default.Add, "Zoom in", tint = Muted, modifier = Modifier.clickable { zoom = (zoom * 2).coerceAtMost(8f) })
                }
            }
            if (selectedTool == "Audio") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Black).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Video volume", color = White, fontSize = 11.sp, modifier = Modifier.width(104.dp))
                        Slider(value = video.videoVolume, onValueChange = video::setVideoVolume, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                        Text("${(video.videoVolume * 100).toInt()}%", color = Muted, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Music volume", color = White, fontSize = 11.sp, modifier = Modifier.width(104.dp))
                        Slider(value = video.musicVolume, onValueChange = video::setMusicVolume, valueRange = 0f..1f, modifier = Modifier.weight(1f), enabled = video.music != null)
                        Text("${(video.musicVolume * 100).toInt()}%", color = Muted, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Fade in", color = White, fontSize = 11.sp, modifier = Modifier.width(104.dp))
                        Slider(value = video.fadeInMs.toFloat(), onValueChange = { video.setFadeIn(it.toLong()) }, valueRange = 0f..10_000f, steps = 9, modifier = Modifier.weight(1f))
                        Text("${video.fadeInMs / 1000f}s", color = Muted, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Fade out", color = White, fontSize = 11.sp, modifier = Modifier.width(104.dp))
                        Slider(value = video.fadeOutMs.toFloat(), onValueChange = { video.setFadeOut(it.toLong()) }, valueRange = 0f..10_000f, steps = 9, modifier = Modifier.weight(1f))
                        Text("${video.fadeOutMs / 1000f}s", color = Muted, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                    }
                    Text("Fade in/out video aur background music dono par apply hota hai.", color = Muted, fontSize = 9.sp)
                }
            }
            Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(10.dp)).background(Black).clickable(enabled = video.clips.isEmpty()) { addClip() }, contentAlignment = Alignment.Center) {
                if (video.clips.isEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Add, null, tint = Purple)
                        Text("Tap + to add video", color = Muted, fontSize = 11.sp)
                    }
                } else {
                    ClipTimeline(video, zoom, Purple)
                }
            }
            listOf("Overlay", "Text", "Audio").forEach { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(track, color = Muted, fontSize = 10.sp, modifier = Modifier.width(54.dp))
                    Box(Modifier.weight(1f).height(25.dp).clip(RoundedCornerShape(5.dp)).background(Black).clickable(enabled = video.clips.isNotEmpty()) {
                        selectedTool = track
                        when (track) {
                            "Text" -> typing = true
                            "Audio" -> musicPicker.launch("audio/*")
                            else -> {}
                        }
                    }, contentAlignment = Alignment.CenterStart) {
                        val count = when (track) {
                            "Text" -> video.layers.count { it.type == LayerType.Text }
                            "Audio" -> if (video.music != null) 1 else 0
                            else -> video.layers.count { it.type != LayerType.Text }
                        }
                        Text(if (count == 0) "+ Add $track" else "$track added: $count", color = if (count == 0) Muted else Purple, fontSize = 9.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tools.forEach { tool ->
                Column(
                    Modifier.width(70.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (selectedTool == tool) Purple.copy(alpha = .16f) else Color.Transparent)
                        .clickable { selectedTool = tool; if (tool == "Captions" && video.clips.isNotEmpty()) { captionStatus = ""; captionDialog = true }; if (video.clips.isNotEmpty() && tool in listOf("Filters", "Effects", "Stickers")) sheet = tool; if (video.clips.isNotEmpty() && tool in listOf("Text", "Audio", "Overlay")) menu = tool }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        when (tool) {
                            "Audio" -> Icons.Default.MusicNote
                            "Text" -> Icons.Default.TextFields
                            "Captions" -> Icons.Default.Subtitles
                            "Stickers" -> Icons.Default.EmojiEmotions
                            "Overlay" -> Icons.Default.Layers
                            "Effects" -> Icons.Default.AutoAwesome
                            "Filters" -> Icons.Default.FilterVintage
                            "Canvas" -> Icons.Default.Crop
                            else -> Icons.Default.ContentCut
                        }, null, tint = if (selectedTool == tool) Purple else White
                    )
                    Text(tool, color = if (selectedTool == tool) Purple else White, fontSize = 10.sp)
                }
            }
        }
    }
}
