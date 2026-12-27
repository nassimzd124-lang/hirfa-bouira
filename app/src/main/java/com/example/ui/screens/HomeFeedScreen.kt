package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.File

@Composable
fun HomeFeedScreen(
    listings: List<Listing>,
    feedType: ListingType,
    selectedCommune: String?,
    selectedCategory: String?,
    myUserId: String?,
    syncSummary: SyncSummary,
    onFeedTypeChange: (ListingType) -> Unit,
    onSelectCommune: (String?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    onLike: (Listing) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenArtisan: (String) -> Unit,
    onChat: (Listing) -> Unit,
    onEdit: (Listing) -> Unit,
    onDelete: (String) -> Unit,
    onCreateClick: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    var showCommuneSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(s.appName, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (selectedCommune.isNullOrBlank()) s.allCommunes else BouiraData.findCommuneDisplay(selectedCommune, lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onSyncNow, modifier = Modifier.testTag("home_sync_button")) {
                    Icon(
                        imageVector = if (syncSummary.isOnline) Icons.Rounded.Sync else Icons.Rounded.CloudOff,
                        contentDescription = s.syncNow,
                        tint = if (syncSummary.failedCount > 0) StatusError else MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalIconButton(onClick = { showCommuneSheet = true }, modifier = Modifier.testTag("home_commune_button")) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = s.chooseCommuneTitle)
                }
            }
        }

        SyncBannerBar(syncSummary, onSyncNow, onRetryFailed)

        // Dual Tab Selector: Showcases / Requests
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(ListingType.SHOWCASE to s.tabShowcases, ListingType.REQUEST to s.tabRequests).forEach { (type, label) ->
                val active = feedType == type
                Button(
                    onClick = { onFeedTypeChange(type) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                        contentColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("feed_tab_${type.raw}")
                ) {
                    Text(label, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        // Filter Chips Row (All Communes default + reset)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "commune_chip") {
                FilterChip(
                    selected = !selectedCommune.isNullOrBlank(),
                    onClick = { showCommuneSheet = true },
                    label = {
                        Text(if (selectedCommune.isNullOrBlank()) s.allCommunes else BouiraData.findCommuneDisplay(selectedCommune, lang))
                    },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = {
                        if (!selectedCommune.isNullOrBlank()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = s.allCommunes,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onSelectCommune(null) }
                            )
                        }
                    }
                )
            }
            item(key = "cat_chip") {
                FilterChip(
                    selected = !selectedCategory.isNullOrBlank(),
                    onClick = { showCategorySheet = true },
                    label = {
                        Text(if (selectedCategory.isNullOrBlank()) s.allCategories else BouiraData.findCategoryDisplay(selectedCategory, lang))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = {
                        if (!selectedCategory.isNullOrBlank()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = s.allCategories,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onSelectCategory(null) }
                            )
                        }
                    }
                )
            }
        }

        // Feed List
        if (listings.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.Workspaces,
                title = s.emptyFeedTitle,
                subtitle = s.emptyFeedSub,
                actionLabel = s.navCreate,
                onAction = onCreateClick,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listings, key = { it.id }) { item ->
                    ListingCard(
                        item = item,
                        isMine = item.authorId == myUserId,
                        onOpenArtisan = { onOpenArtisan(item.authorId) },
                        onLike = { onLike(item) },
                        onOpenComments = { onOpenComments(item.id) },
                        onCall = { MediaAndIntents.openDialer(context, item.authorPhone) },
                        onChat = { onChat(item) },
                        onEdit = { onEdit(item) },
                        onDelete = { confirmDeleteId = item.id }
                    )
                }
            }
        }
    }

    if (showCommuneSheet) {
        CommunePickerBottomSheet(
            selectedCommune = selectedCommune,
            allowAll = true,
            onSelect = onSelectCommune,
            onDismiss = { showCommuneSheet = false }
        )
    }
    if (showCategorySheet) {
        CategoryPickerBottomSheet(
            selectedCategory = selectedCategory,
            allowAll = true,
            onSelect = onSelectCategory,
            onDismiss = { showCategorySheet = false }
        )
    }
    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text(s.delete) },
            text = { Text(if (lang == AppLanguage.FR) "Supprimer définitivement cette publication ?" else "هل تريد حذف هذا المنشور نهائياً؟") },
            confirmButton = {
                TextButton(onClick = { onDelete(id); confirmDeleteId = null }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteId = null }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
fun ListingCard(
    item: Listing,
    isMine: Boolean,
    onOpenArtisan: () -> Unit,
    onLike: () -> Unit,
    onOpenComments: () -> Unit,
    onCall: () -> Unit,
    onChat: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var playingVideo by remember { mutableStateOf(false) }

    HirfaCard {
        // Author Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenArtisan),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatar(
                    urlOrPath = item.authorAvatarUrl,
                    name = item.authorName,
                    isOnline = item.authorIsOnline,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            item.authorName.ifBlank { if (lang == AppLanguage.FR) "Artisan" else "حرفي" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.authorLivenessVerified) {
                            Icon(Icons.Rounded.Verified, contentDescription = s.livenessBadge, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        "${BouiraData.findCommuneDisplay(item.commune, lang)} • ${BouiraData.findCategoryDisplay(item.category, lang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.syncState != SyncState.SYNCED) {
                SyncStateChip(item.syncState)
            }
            if (isMine) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = s.edit)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(s.edit) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(item.title, style = MaterialTheme.typography.titleLarge)
        if (item.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }

        // Price & Verification badges
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.priceLabel.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        item.priceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (item.mediaVerificationStatus != VerificationStatus.NONE) {
                VerificationBadge(item.mediaVerificationStatus)
            }
        }

        // Real Photo or Short Video (ZERO emoji/icon boxes!)
        val mediaSrc = item.displayMedia
        if (mediaSrc.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            val mediaModel: Any = remember(mediaSrc) {
                if (mediaSrc.startsWith("http") || mediaSrc.startsWith("content://")) mediaSrc
                else File(mediaSrc)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (item.mediaType == MediaType.VIDEO) {
                    if (playingVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                                    setVideoURI(if (mediaSrc.startsWith("http") || mediaSrc.startsWith("content://")) Uri.parse(mediaSrc) else Uri.fromFile(File(mediaSrc)))
                                    setOnPreparedListener { start() }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().clickable { playingVideo = true },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = mediaModel,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(color = Color.Black.copy(alpha = 0.55f), shape = RoundedCornerShape(50)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.padding(14.dp).size(32.dp))
                            }
                        }
                    }
                } else {
                    AsyncImage(
                        model = mediaModel,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Social links (Facebook / Instagram) if provided
        val fb = item.facebookUrl.ifBlank { item.authorFacebook }
        val ig = item.instagramUrl.ifBlank { item.authorInstagram }
        if (fb.isNotBlank() || ig.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fb.isNotBlank()) {
                    OutlinedButton(
                        onClick = { MediaAndIntents.openSafeExternalUrl(context, fb) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = SocialFacebook, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.openFacebook, color = SocialFacebook, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (ig.isNotBlank()) {
                    OutlinedButton(
                        onClick = { MediaAndIntents.openSafeExternalUrl(context, ig) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = SocialInstagram, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.openInstagram, color = SocialInstagram, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(6.dp))

        // Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLike, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        if (item.isLikedByMe) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = s.like,
                        tint = if (item.isLikedByMe) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("${item.likesCount}", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onOpenComments, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = s.comments, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.comments, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (!isMine) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.authorPhone.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCall,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = s.call, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.call, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = onChat,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = s.chat, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.chat, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) { Text(s.edit) }
                    TextButton(onClick = onDelete) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    comments: List<CommentItem>,
    myUserId: String?,
    onAdd: (String, CommentItem?) -> Unit,
    onDelete: (String) -> Unit,
    onMessageAuthor: (CommentItem) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalHirfaStrings.current
    var text by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<CommentItem?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(s.comments, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            if (LocalAppLanguage.current == AppLanguage.FR) "Aucun commentaire pour le moment." else "لا توجد تعليقات بعد. كن أول من يعلّق!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { c ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        UserAvatar(c.authorAvatarUrl, c.authorName, size = 28.dp)
                                        Text(c.authorName, style = MaterialTheme.typography.titleSmall)
                                    }
                                    if (c.syncState != SyncState.SYNCED) SyncStateChip(c.syncState)
                                }
                                if (!c.replyToAuthorName.isNullOrBlank()) {
                                    Text("↳ ${c.replyToAuthorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(c.body, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { replyTarget = c }) { Text(s.reply, style = MaterialTheme.typography.labelSmall) }
                                    if (c.authorId != myUserId) {
                                        TextButton(onClick = { onMessageAuthor(c) }) { Text(s.chat, style = MaterialTheme.typography.labelSmall) }
                                    } else {
                                        TextButton(onClick = { onDelete(c.id) }) { Text(s.delete, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (replyTarget != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${s.reply}: ${replyTarget!!.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { replyTarget = null }) { Icon(Icons.Rounded.Close, contentDescription = s.cancel, modifier = Modifier.size(16.dp)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(s.typeMessagePlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            onAdd(text.trim(), replyTarget)
                            text = ""
                            replyTarget = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = s.send, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
