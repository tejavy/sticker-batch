package com.tejaswi.stickerbatch

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tejaswi.stickerbatch.data.StickerPack
import com.tejaswi.stickerbatch.data.PackNames
import com.tejaswi.stickerbatch.data.StickerProcessor
import com.tejaswi.stickerbatch.data.StickerRepository
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { StickerBatchTheme { StickerBatchApp() } }
    }
}

private val Forest = Color(0xFF183A33)
private val Lime = Color(0xFFDDF66D)
private val Canvas = Color(0xFFF6F8F2)
private val Mist = Color(0xFFE8EEE7)

@Composable
private fun StickerBatchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.lightColorScheme(
            primary = Forest,
            onPrimary = Color.White,
            primaryContainer = Lime,
            onPrimaryContainer = Forest,
            secondary = Color(0xFF52655E),
            background = Canvas,
            surface = Color.White,
            surfaceVariant = Mist,
            outline = Color(0xFFBBC7BF),
            error = Color(0xFFBA1A1A)
        ),
        typography = androidx.compose.material3.Typography(
            headlineLarge = androidx.compose.ui.text.TextStyle(
                fontSize = 34.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold
            ),
            headlineSmall = androidx.compose.ui.text.TextStyle(
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold
            ),
            titleMedium = androidx.compose.ui.text.TextStyle(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold
            ),
            bodyMedium = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
        ),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StickerBatchApp() {
    val context = LocalContext.current
    val repository = remember { StickerRepository(context.applicationContext) }
    val processor = remember { StickerProcessor(context.applicationContext, repository) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var packName by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    var packs by remember { mutableStateOf(repository.loadPacks()) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var packToDelete by remember { mutableStateOf<StickerPack?>(null) }
    var pendingFolderPackId by remember { mutableStateOf<String?>(null) }
    var syncingPackId by remember { mutableStateOf<String?>(null) }
    var syncProgress by remember { mutableIntStateOf(0) }
    var pendingIndividualUri by remember { mutableStateOf<Uri?>(null) }
    var addingStickerPackId by remember { mutableStateOf<String?>(null) }
    var addingIndividualUri by remember { mutableStateOf<String?>(null) }
    val existingNamedPack = packs.firstOrNull { PackNames.match(it.name, packName) }

    val singleImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) pendingIndividualUri = uri
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val incoming = buildList {
                data?.data?.let(::add)
                data?.clipData?.let { clip ->
                    for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri)
                }
            }
            incoming.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val combined = (selectedUris + incoming).distinct()
            selectedUris = combined.take(StickerProcessor.MAX_STICKERS)
            if (combined.size > StickerProcessor.MAX_STICKERS) {
                scope.launch { snackbar.showSnackbar("WhatsApp allows up to 30 stickers per pack") }
            }
        }
    }

    val addToWhatsApp = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_CANCELED) {
            result.data?.getStringExtra("validation_error")?.let { error ->
                Toast.makeText(context, "WhatsApp rejected the pack: $error", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun pickImages() {
        imagePicker.launch(
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
        )
    }

    fun exportPack(pack: StickerPack) {
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
            putExtra("sticker_pack_id", pack.identifier)
            putExtra("sticker_pack_authority", "${context.packageName}.stickercontentprovider")
            putExtra("sticker_pack_name", pack.name)
        }
        val handlers = context.packageManager.queryIntentActivities(intent, 0)
        if (handlers.isEmpty()) {
            Toast.makeText(context, "Install or update WhatsApp to add this pack", Toast.LENGTH_LONG).show()
            return
        }
        try {
            addToWhatsApp.launch(Intent.createChooser(intent, "Add with WhatsApp"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "WhatsApp could not be opened", Toast.LENGTH_LONG).show()
        }
    }

    fun addOneSticker(pack: StickerPack, sourceUri: Uri) {
        if (isProcessing || syncingPackId != null || addingStickerPackId != null) {
            scope.launch { snackbar.showSnackbar("Finish the current pack operation first") }
            return
        }
        pendingIndividualUri = null
        scope.launch {
            addingStickerPackId = pack.identifier
            addingIndividualUri = sourceUri.toString()
            runCatching {
                processor.appendStickerToPack(pack, sourceUri)
            }.onSuccess { updated ->
                packs = repository.loadPacks()
                Toast.makeText(
                    context,
                    "Sticker added to ${updated.name}. Confirm the update in WhatsApp.",
                    Toast.LENGTH_LONG
                ).show()
                exportPack(updated)
            }.onFailure { error ->
                snackbar.showSnackbar(error.message ?: "The sticker could not be added")
            }
            addingStickerPackId = null
            addingIndividualUri = null
        }
    }

    fun performFolderSync(pack: StickerPack, folderUri: Uri) {
        if (syncingPackId != null || isProcessing || addingStickerPackId != null) return
        scope.launch {
            syncingPackId = pack.identifier
            syncProgress = 0
            runCatching {
                processor.syncPackFromFolder(pack, folderUri) { done, _ ->
                    scope.launch { syncProgress = done }
                }
            }.onSuccess { updated ->
                packs = repository.loadPacks()
                syncingPackId = null
                syncProgress = 0
                val result = snackbar.showSnackbar(
                    message = "Synced ${updated.stickers.size} stickers from the folder",
                    actionLabel = "Update WhatsApp"
                )
                if (result == SnackbarResult.ActionPerformed) exportPack(updated)
            }.onFailure { error ->
                syncingPackId = null
                syncProgress = 0
                snackbar.showSnackbar(error.message ?: "Folder sync failed")
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val packId = pendingFolderPackId
        pendingFolderPackId = null
        if (result.resultCode != Activity.RESULT_OK || packId == null) return@rememberLauncherForActivityResult
        val folderUri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folderUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        packs.firstOrNull { it.identifier == packId }?.let { performFolderSync(it, folderUri) }
    }

    fun chooseSyncFolder(pack: StickerPack) {
        if (syncingPackId != null || isProcessing || addingStickerPackId != null) return
        pendingFolderPackId = pack.identifier
        folderPicker.launch(
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                )
            }
        )
    }

    fun syncPack(pack: StickerPack) {
        val linkedFolder = pack.sourceFolderUri?.let(Uri::parse)
        if (linkedFolder == null) chooseSyncFolder(pack) else performFolderSync(pack, linkedFolder)
    }

    pendingIndividualUri?.let { sourceUri ->
        AlertDialog(
            onDismissRequest = {
                if (addingStickerPackId == null) pendingIndividualUri = null
            },
            title = { Text("Add one real sticker") },
            text = {
                if (packs.isEmpty()) {
                    Text("WhatsApp only accepts third-party stickers through packs. Create a pack with at least 3 stickers first, then add individual stickers to it here.")
                } else {
                    Column {
                        Text("Choose the pack WhatsApp should update with this sticker.")
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(packs, key = { it.identifier }) { pack ->
                                FilledTonalButton(
                                    onClick = { addOneSticker(pack, sourceUri) },
                                    enabled = addingStickerPackId == null && pack.stickers.size < StickerProcessor.MAX_STICKERS,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        if (pack.stickers.size >= StickerProcessor.MAX_STICKERS) {
                                            "${pack.name} · full"
                                        } else {
                                            "${pack.name} · ${pack.stickers.size}/30"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (packs.isEmpty()) {
                    TextButton(onClick = { pendingIndividualUri = null }) { Text("Got it") }
                }
            },
            dismissButton = {
                if (packs.isNotEmpty()) {
                    TextButton(onClick = { pendingIndividualUri = null }) { Text("Cancel") }
                }
            }
        )
    }

    packToDelete?.let { pack ->
        AlertDialog(
            onDismissRequest = { packToDelete = null },
            title = { Text("Delete ${pack.name}?") },
            text = { Text("This removes the local converted files. A copy already imported into WhatsApp may remain there.") },
            confirmButton = {
                TextButton(onClick = {
                    if (repository.removePack(pack.identifier)) packs = repository.loadPacks()
                    packToDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { packToDelete = null }) { Text("Cancel") } }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(10.dp), color = Lime) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Forest,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Sticker Batch", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Canvas)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                HeroCard(
                    onPick = ::pickImages,
                    onAddOne = { singleImagePicker.launch("image/*") },
                    adding = addingStickerPackId != null
                )
            }

            item {
                SectionHeader(
                    number = "01",
                    title = "Choose your images",
                    trailing = "${selectedUris.size}/30"
                )
            }

            item {
                SelectionPanel(
                    uris = selectedUris,
                    onPick = ::pickImages,
                    onAddOne = { pendingIndividualUri = it },
                    addingUri = addingIndividualUri,
                    onRemove = { removed -> selectedUris = selectedUris.filterNot { it == removed } }
                )
            }

            item {
                SectionHeader(number = "02", title = "Name your pack")
            }

            item {
                PackDetailsForm(
                    packName = packName,
                    publisher = publisher,
                    nameAlreadyExists = existingNamedPack != null,
                    enabled = !isProcessing,
                    onPackNameChange = { packName = it.take(128) },
                    onPublisherChange = { publisher = it.take(128) }
                )
            }

            item {
                ConversionCard(
                    selectedCount = selectedUris.size,
                    processing = isProcessing,
                    progress = progress,
                    onConvert = {
                        when {
                            selectedUris.size < StickerProcessor.MIN_STICKERS -> scope.launch {
                                snackbar.showSnackbar("Choose at least 3 images for a WhatsApp pack")
                            }
                            packName.isBlank() -> scope.launch { snackbar.showSnackbar("Enter a pack name") }
                            publisher.isBlank() -> scope.launch { snackbar.showSnackbar("Enter a creator name") }
                            existingNamedPack != null -> scope.launch {
                                val result = snackbar.showSnackbar(
                                    message = "\"${existingNamedPack.name}\" already exists",
                                    actionLabel = "Add existing"
                                )
                                if (result == SnackbarResult.ActionPerformed) exportPack(existingNamedPack)
                            }
                            addingStickerPackId != null -> scope.launch {
                                snackbar.showSnackbar("Finish adding the individual sticker first")
                            }
                            else -> scope.launch {
                                isProcessing = true
                                progress = 0
                                runCatching {
                                    processor.createPack(selectedUris, packName, publisher) { done, _ ->
                                        scope.launch { progress = done }
                                    }
                                }.onSuccess { pack ->
                                    packs = repository.loadPacks()
                                    selectedUris = emptyList()
                                    packName = ""
                                    progress = 0
                                    snackbar.showSnackbar("Named pack published — opening WhatsApp")
                                    exportPack(pack)
                                }.onFailure { error ->
                                    snackbar.showSnackbar(error.message ?: "Conversion failed")
                                }
                                isProcessing = false
                            }
                        }
                    }
                )
            }

            if (packs.isNotEmpty()) {
                item { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)) }
                item { SectionHeader(number = "03", title = "Your packs", trailing = packs.size.toString()) }
                items(packs, key = { it.identifier }) { pack ->
                    SavedPackCard(
                        pack = pack,
                        trayPath = repository.packDirectory(pack.identifier).resolve(pack.trayImageFile),
                        onAdd = { exportPack(pack) },
                        onSync = { syncPack(pack) },
                        onChooseFolder = { chooseSyncFolder(pack) },
                        syncing = syncingPackId == pack.identifier,
                        syncProgress = syncProgress,
                        actionsEnabled = syncingPackId == null && !isProcessing && addingStickerPackId == null,
                        onDelete = { packToDelete = pack }
                    )
                }
            }

            item { PrivacyNote() }
        }
    }
}

@Composable
private fun HeroCard(
    onPick: () -> Unit,
    onAddOne: () -> Unit,
    adding: Boolean
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Forest)
    ) {
        Column(Modifier.padding(24.dp)) {
            Surface(color = Lime.copy(alpha = 0.14f), shape = CircleShape) {
                Text(
                    "BULK CONVERTER",
                    color = Lime,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("Make a pack—or send just one.", color = Color.White, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(10.dp))
            Text(
                "Every image is resized to 512 × 512, compressed, scrubbed of metadata, and prepared for WhatsApp.",
                color = Color.White.copy(alpha = 0.74f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onPick,
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Forest),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(9.dp))
                Text("Select images", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onAddOne,
                enabled = !adding,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp)
            ) {
                if (adding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                }
                Spacer(Modifier.width(9.dp))
                Text(if (adding) "Adding sticker…" else "Add one sticker", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionHeader(number: String, title: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(number, color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        trailing?.let {
            Surface(color = Mist, shape = CircleShape) {
                Text(it, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SelectionPanel(
    uris: List<Uri>,
    onPick: () -> Unit,
    onAddOne: (Uri) -> Unit,
    addingUri: String?,
    onRemove: (Uri) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        if (uris.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(color = Mist, shape = CircleShape) {
                    Icon(Icons.Outlined.Collections, null, tint = Forest, modifier = Modifier.padding(15.dp).size(26.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("No images selected", fontWeight = FontWeight.SemiBold)
                Text("JPG, PNG, and WebP are supported", color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(14.dp))
                OutlinedButton(onClick = onPick) { Text("Browse files") }
            }
        } else {
            Column(Modifier.padding(vertical = 16.dp)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uris, key = { it.toString() }) { uri ->
                        Box {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Selected image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(16.dp)).background(Mist)
                            )
                            Surface(
                                shape = CircleShape,
                                color = Forest,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                            ) {
                                IconButton(onClick = { onRemove(uri) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, "Remove image", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Lime,
                                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onAddOne(uri) },
                                    enabled = addingUri == null,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    if (addingUri == uri.toString()) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Forest
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            "Add this image to an existing sticker pack",
                                            tint = Forest,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onPick, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add more images")
                }
                Text(
                    "Tap the arrow on any image to add only that sticker to an existing pack.",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun PackDetailsForm(
    packName: String,
    publisher: String,
    nameAlreadyExists: Boolean,
    enabled: Boolean,
    onPackNameChange: (String) -> Unit,
    onPublisherChange: (String) -> Unit
) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(
                value = packName,
                onValueChange = onPackNameChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                isError = nameAlreadyExists,
                label = { Text("Pack name") },
                placeholder = { Text("Weekend reactions") },
                supportingText = if (nameAlreadyExists) {
                    { Text("A pack with this name already exists") }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = publisher,
                onValueChange = onPublisherChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                label = { Text("Creator") },
                placeholder = { Text("Your name") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}

@Composable
private fun ConversionCard(
    selectedCount: Int,
    processing: Boolean,
    progress: Int,
    onConvert: () -> Unit
) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Lime.copy(alpha = 0.34f))) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(Icons.Default.Image, "512 × 512")
                Spacer(Modifier.width(8.dp))
                StatusChip(Icons.Default.Lock, "Metadata-free")
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onConvert,
                enabled = !processing,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp)
            ) {
                if (processing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text("Converting $progress of $selectedCount…")
                } else {
                    Icon(Icons.Default.AutoAwesome, null)
                    Spacer(Modifier.width(9.dp))
                    Text("Publish $selectedCount images", fontWeight = FontWeight.Bold)
                }
            }
            AnimatedVisibility(processing) {
                LinearProgressIndicator(
                    progress = { if (selectedCount == 0) 0f else progress.toFloat() / selectedCount },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape),
                    color = Forest,
                    trackColor = Color.White.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun StatusChip(icon: ImageVector, label: String) {
    Surface(color = Color.White.copy(alpha = 0.8f), shape = CircleShape) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Forest, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Forest)
        }
    }
}

@Composable
private fun SavedPackCard(
    pack: StickerPack,
    trayPath: Any,
    onAdd: () -> Unit,
    onSync: () -> Unit,
    onChooseFolder: () -> Unit,
    syncing: Boolean,
    syncProgress: Int,
    actionsEnabled: Boolean,
    onDelete: () -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = trayPath,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(70.dp).clip(RoundedCornerShape(16.dp)).background(Mist)
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(pack.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pack.stickers.size} stickers · ${pack.publisher}", color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                    Text(
                        if (pack.sourceFolderUri == null) {
                            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(pack.createdAt))
                        } else {
                            "Synced ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(pack.imageDataVersion.toLongOrNull() ?: pack.createdAt))}"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
                    )
                }
                IconButton(onClick = onDelete, enabled = actionsEnabled) {
                    Icon(Icons.Default.DeleteOutline, "Delete pack")
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onSync,
                    enabled = actionsEnabled,
                    contentPadding = PaddingValues(horizontal = 13.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (syncing) {
                        CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(7.dp))
                        Text("Syncing $syncProgress")
                    } else {
                        Icon(
                            if (pack.sourceFolderUri == null) Icons.Default.FolderOpen else Icons.Default.Sync,
                            null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(if (pack.sourceFolderUri == null) "Link folder" else "Sync folder")
                    }
                }
                if (pack.sourceFolderUri != null) {
                    IconButton(onClick = onChooseFolder, enabled = actionsEnabled) {
                        Icon(Icons.Default.FolderOpen, "Choose a different sync folder")
                    }
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onAdd,
                    enabled = actionsEnabled,
                    contentPadding = PaddingValues(horizontal = 13.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }
    }
}

@Composable
private fun PrivacyNote() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Default.CheckCircle, null, tint = Forest, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text(
            "Private by design. Images never leave your phone. EXIF, location, camera details, XMP, color profiles, comments, and timestamps are stripped from every saved file.",
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
