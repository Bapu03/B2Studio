package com.b2studio.videoeditor

import android.net.Uri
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Black = Color(0xFF08080B)
private val Panel = Color(0xFF15151C)
private val Panel2 = Color(0xFF20202A)
private val Purple = Color(0xFF9B5CFF)
private val Muted = Color(0xFF9696A5)
private val White = Color(0xFFF7F5FA)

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
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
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
                    onBack = { page = "Home" },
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
                    }
                )
            }
        }
    }
}

@Composable
fun MainShell(page: String, onPageChange: (String) -> Unit, onNewProject: () -> Unit) {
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
            "Home" -> HomeScreen(Modifier.padding(padding), onNewProject)
            "Projects" -> ProjectsScreen(Modifier.padding(padding), onNewProject)
            "Templates" -> SimpleListScreen(Modifier.padding(padding), "Templates", "Creative starting points", listOf("Cinematic Intro", "Travel Reel", "Beat Sync", "Birthday Story"))
            else -> ProfileScreen(Modifier.padding(padding))
        }
    }
}

@Composable
fun HomeScreen(modifier: Modifier = Modifier, onNewProject: () -> Unit) {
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
        item {
            EmptyProjectCard(onNewProject)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile("1080p", "Export quality", Modifier.weight(1f))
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
fun ProjectsScreen(modifier: Modifier = Modifier, onNewProject: () -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Projects", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = "", onValueChange = {}, readOnly = true,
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
            listOf("All", "Drafts", "Exported").forEachIndexed { i, text ->
                Surface(color = if (i == 0) Purple.copy(alpha = .2f) else Panel, shape = CircleShape) {
                    Text(text, color = if (i == 0) Purple else Muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontSize = 12.sp)
                }
            }
        }
        EmptyProjectCard(onNewProject)
    }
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

@Composable
fun EditorScreen(videoUri: Uri?, onBack: () -> Unit, onPickVideo: () -> Unit) {
    val video = rememberVideoState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableStateOf(1f) }
    fun importClip(uri: Uri) {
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
    var typing by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) video.addLayer(LayerType.Photo, uri = uri)
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) video.setMusicTrack(uri)
    }
    val addPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (typing) {
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text("Text likho") },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }) },
            confirmButton = {
                TextButton(onClick = {
                    if (input.isNotBlank()) video.addLayer(LayerType.Text, input.trim())
                    input = ""
                    typing = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel") } }
        )
    }
    LaunchedEffect(videoUri) { videoUri?.let { importClip(it) } }
    fun cut(ok: Boolean) {
        if (!ok) Toast.makeText(context, "Playhead ko clip ke beech mein rakho", Toast.LENGTH_SHORT).show()
    }
    BackHandler(onBack = onBack)
    var selectedTool by remember { mutableStateOf("Edit") }
    val tools = listOf("Edit", "Audio", "Text", "Stickers", "Overlay", "Effects", "Filters", "Canvas")
    Column(Modifier.fillMaxSize().background(Black)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = White) }
            Column(Modifier.weight(1f)) {
                Text("New project", color = White, fontWeight = FontWeight.SemiBold)
                Text("Draft • ${video.ratio.label}", color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { video.undo() }, enabled = video.canUndo) { Icon(Icons.Default.Undo, null, tint = if (video.canUndo) White else Muted) }
            IconButton(onClick = { video.redo() }, enabled = video.canRedo) { Icon(Icons.Default.Redo, null, tint = if (video.canRedo) White else Muted) }
            Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Purple), contentPadding = PaddingValues(horizontal = 14.dp)) {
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
                    if (selectedTool == "Filters" && clip != null) {
                        VideoFilter.values().forEach { option(it.label, clip.filter == it) { video.setFilter(it) } }
                    }
                    if (selectedTool == "Effects" && clip != null) {
                        VideoEffect.values().forEach { option(it.label, clip.effect == it) { video.setEffect(it) } }
                    }
                    if (selectedTool == "Canvas") {
                        CanvasRatio.values().forEach { option(it.label, video.ratio == it) { video.ratio = it } }
                    }
                    if (video.clips.isNotEmpty()) {
                        if (selectedTool == "Text") option("+ Text", false) { typing = true }
                        if (selectedTool == "Stickers") stickers.forEach { option(it, false) { video.addLayer(LayerType.Sticker, it) } }
                        if (selectedTool == "Overlay") option("+ Photo", false) { addPhoto() }
                        if (selectedTool in listOf("Text", "Stickers", "Overlay") && video.selectedLayer != null) {
                            option("Bigger", false) { video.resizeLayer(1.2f) }
                            option("Smaller", false) { video.resizeLayer(1 / 1.2f) }
                            if (selectedTool == "Text") option("Color", false) { video.nextColor() }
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
                            else -> addPhoto()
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
                        .clickable { selectedTool = tool }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        when (tool) {
                            "Audio" -> Icons.Default.MusicNote
                            "Text" -> Icons.Default.TextFields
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
