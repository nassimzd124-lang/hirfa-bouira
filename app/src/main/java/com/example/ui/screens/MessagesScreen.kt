package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun MessagesListScreen(
    threads: List<ChatThread>,
    onOpenThread: (ChatThread) -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(s.navMessages, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(s.bouiraProvince, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (threads.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Forum,
                title = if (lang == AppLanguage.FR) "Aucune conversation" else "لا توجد محادثات بعد",
                subtitle = if (lang == AppLanguage.FR) "Contactez un artisan de n'importe quelle commune de Bouira." else "تواصل مع أي حرفي أو زبون عبر جميع بلديات البويرة الـ 45.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(threads, key = { it.id }) { t ->
                    HirfaCard(modifier = Modifier.clickable { onOpenThread(t) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            UserAvatar(t.otherUserAvatarUrl, t.otherUserName, isOnline = t.otherUserIsOnline, size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(t.otherUserName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        BouiraData.findCommuneDisplay(t.otherUserCommune, lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    t.lastMessageText.ifBlank { if (t.otherUserIsOnline) s.onlineNow else s.offlineNow },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (t.syncState != SyncState.SYNCED) SyncStateChip(t.syncState)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatConversationScreen(
    thread: ChatThread,
    messages: List<ChatMessage>,
    myUserId: String,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onSendVoice: (File, Int) -> Unit,
    onSendLocation: (Double, Double, String) -> Unit,
    onDeleteForMe: (String) -> Unit,
    onDeleteForEveryone: (String) -> Unit,
    onBlockToggle: () -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current

    var input by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // Real voice recording state
    val recorder = remember { VoiceRecorderHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordElapsedSec by remember { mutableIntStateOf(0) }

    // Real voice playback state
    val player = remember { VoicePlayerHelper(context) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var playPosMs by remember { mutableIntStateOf(0) }
    var playDurMs by remember { mutableIntStateOf(1) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            player.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordElapsedSec = 0
            while (isRecording) {
                delay(1000)
                recordElapsedSec++
            }
        }
    }

    LaunchedEffect(playingMsgId) {
        while (playingMsgId != null) {
            if (player.isPlaying()) {
                playPosMs = player.currentPosition()
                val d = player.duration()
                if (d > 0) playDurMs = d
            }
            delay(250)
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (recorder.startRecording() != null) isRecording = true
            else onShowToast(if (lang == AppLanguage.FR) "Impossible de démarrer le micro" else "تعذر تشغيل الميكروفون")
        } else {
            onShowToast(if (lang == AppLanguage.FR) "Autorisation micro requise" else "يلزم منح صلاحية الميكروفون لتسجيل الصوت")
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val loc = MediaAndIntents.getLastKnownLocation(context)
            if (loc != null) {
                onSendLocation(loc.latitude, loc.longitude, BouiraData.findCommuneDisplay(thread.otherUserCommune, lang))
            } else {
                onShowToast(if (lang == AppLanguage.FR) "Activez le GPS pour obtenir votre position" else "فعّل GPS للحصول على موقعك الحالي")
            }
        } else {
            onShowToast(if (lang == AppLanguage.FR) "Permission de localisation refusée" else "تم رفض صلاحية الموقع الجغرافي")
        }
    }

    val blocked = thread.isBlockedByMe || thread.isBlockedByOther

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.close)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UserAvatar(thread.otherUserAvatarUrl, thread.otherUserName, isOnline = thread.otherUserIsOnline, size = 38.dp)
                        Column {
                            Text(thread.otherUserName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${if (thread.otherUserIsOnline) s.onlineNow else s.offlineNow} • ${BouiraData.findCommuneDisplay(thread.otherUserCommune, lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (thread.otherUserIsOnline) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (thread.otherUserPhone.isNotBlank()) {
                        IconButton(onClick = { MediaAndIntents.openDialer(context, thread.otherUserPhone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = s.call)
                        }
                    }
                    IconButton(onClick = onBlockToggle) {
                        Icon(
                            if (thread.isBlockedByMe) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                            contentDescription = if (thread.isBlockedByMe) s.unblockUser else s.blockUser,
                            tint = if (thread.isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(pad).imePadding()) {
            if (blocked) {
                Surface(color = StatusErrorSoft, modifier = Modifier.fillMaxWidth()) {
                    Text(s.blockedChatBanner, color = StatusError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == myUserId
                    val isThisPlaying = playingMsgId == msg.id
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isMine) Alignment.CenterStart else Alignment.CenterEnd
                    ) {
                        Surface(
                            color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .combinedClickable(
                                    onClick = { deleteTarget = msg },
                                    onLongClick = { deleteTarget = msg }
                                )
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                if (msg.deletedForEveryone) {
                                    Text(s.deletedMessageText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else when (msg.type) {
                                    MessageType.TEXT -> Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                    MessageType.VOICE -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            IconButton(
                                                onClick = {
                                                    if (isThisPlaying) {
                                                        player.stop(); playingMsgId = null
                                                    } else if (msg.playableAudio.isNotBlank()) {
                                                        if (player.isMediaVolumeMuted()) onShowToast(s.volumeMutedWarning)
                                                        playingMsgId = msg.id
                                                        playPosMs = 0
                                                        playDurMs = msg.audioDurationMs.coerceAtLeast(1000)
                                                        player.play(
                                                            messageId = msg.id,
                                                            source = msg.playableAudio,
                                                            onPreparedDuration = { d -> if (d > 0) playDurMs = d },
                                                            onCompleted = { playingMsgId = null; playPosMs = 0 },
                                                            onError = {
                                                                playingMsgId = null
                                                                onShowToast(if (lang == AppLanguage.FR) "Lecture audio impossible" else "تعذر تشغيل التسجيل الصوتي")
                                                            }
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    if (isThisPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                                                    contentDescription = "Play/Pause",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Slider(
                                                    value = if (isThisPlaying && playDurMs > 0) (playPosMs.toFloat() / playDurMs).coerceIn(0f, 1f) else 0f,
                                                    onValueChange = { frac ->
                                                        if (isThisPlaying) {
                                                            val target = (frac * playDurMs).toInt()
                                                            player.seekTo(target)
                                                            playPosMs = target
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Text(
                                                    if (isThisPlaying) "${MediaAndIntents.formatDuration(playPosMs)} / ${MediaAndIntents.formatDuration(playDurMs)}"
                                                    else MediaAndIntents.formatDuration(msg.audioDurationMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    MessageType.LOCATION -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = StatusError)
                                            Column {
                                                Text(msg.locationLabel.ifBlank { s.sendLocation }, style = MaterialTheme.typography.titleSmall)
                                                if (msg.lat != null && msg.lng != null) {
                                                    Text("%.4f, %.4f".format(msg.lat, msg.lng), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    TextButton(onClick = { MediaAndIntents.openInGoogleMaps(context, msg.lat, msg.lng, msg.locationLabel) }) {
                                                        Text(s.openInMaps, style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    MessageType.IMAGE -> Text(msg.text.ifBlank { "Image" })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (msg.syncState != SyncState.SYNCED) {
                                        Icon(
                                            if (msg.syncState == SyncState.FAILED) Icons.Rounded.ErrorOutline else Icons.Rounded.Schedule,
                                            contentDescription = msg.syncState.raw,
                                            tint = if (msg.syncState == SyncState.FAILED) StatusError else StatusWarning,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        msg.createdAt.substringAfter("T").take(5),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!blocked) {
                // Quick replies
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(BouiraData.quickReplies(lang)) { qr ->
                        AssistChip(onClick = { onSendText(qr) }, label = { Text(qr, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                // Bottom Composer (Text / Location / Real Voice Recording)
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    if (isRecording) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp).navigationBarsPadding(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { recorder.stopAndDiscard(); isRecording = false }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.cancel, tint = StatusError)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(StatusError))
                                Text("${s.recordingVoice} ${MediaAndIntents.formatDuration(recordElapsedSec * 1000)}", style = MaterialTheme.typography.titleSmall)
                            }
                            Button(onClick = {
                                val res = recorder.stopAndKeep()
                                isRecording = false
                                if (res != null) onSendVoice(res.first, res.second)
                            }) {
                                Text(s.send)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).navigationBarsPadding(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (fine) {
                                    val loc = MediaAndIntents.getLastKnownLocation(context)
                                    if (loc != null) onSendLocation(loc.latitude, loc.longitude, BouiraData.findCommuneDisplay(thread.otherUserCommune, lang))
                                    else onShowToast(if (lang == AppLanguage.FR) "Activez le GPS" else "فعّل GPS لإرسال موقعك")
                                } else {
                                    locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                }
                            }) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = s.sendLocation, tint = MaterialTheme.colorScheme.primary)
                            }
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                placeholder = { Text(s.typeMessagePlaceholder) },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f).testTag("chat_message_input")
                            )
                            Spacer(Modifier.width(4.dp))
                            if (input.isNotBlank()) {
                                FilledIconButton(onClick = { onSendText(input); input = "" }) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = s.send)
                                }
                            } else {
                                FilledTonalIconButton(onClick = {
                                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        if (recorder.startRecording() != null) isRecording = true
                                    } else {
                                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }) {
                                    Icon(Icons.Rounded.Mic, contentDescription = s.recordingVoice, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(s.delete) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDeleteForMe(target.id); deleteTarget = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(s.deleteForMe)
                    }
                    if (target.senderId == myUserId && !target.deletedForEveryone) {
                        Button(
                            onClick = { onDeleteForEveryone(target.id); deleteTarget = null },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.deleteForEveryone)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(s.cancel) } }
        )
    }
}
