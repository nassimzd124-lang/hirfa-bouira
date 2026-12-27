package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtisanProfileScreen(
    artisan: UserProfile,
    artisanListings: List<Listing>,
    reviews: List<ReviewItem>,
    myUserId: String?,
    isBlockedByMe: Boolean,
    onBack: () -> Unit,
    onChat: () -> Unit,
    onBlockToggle: () -> Unit,
    onSubmitReview: (Int, String, String) -> Unit,
    onReplyToReview: (String, String) -> Unit,
    onUpdateDefenseStatement: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val isMe = artisan.id == myUserId

    var showReviewDialog by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ReviewItem?>(null) }
    var defenseText by remember(artisan.defenseStatement) { mutableStateOf(artisan.defenseStatement) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(artisan.fullName.ifBlank { if (lang == AppLanguage.FR) "Profil artisan" else "بطاقة الحرفي" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.close)
                    }
                },
                actions = {
                    if (!isMe) {
                        TextButton(onClick = onBlockToggle) {
                            Text(if (isBlockedByMe) s.unblockUser else s.blockUser, color = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                HirfaCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        UserAvatar(artisan.avatarUrl, artisan.fullName, isOnline = artisan.isOnline, size = 72.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(artisan.fullName, style = MaterialTheme.typography.headlineSmall)
                                if (artisan.livenessVerified) {
                                    Icon(Icons.Rounded.Verified, contentDescription = s.livenessBadge, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(BouiraData.findCategoryDisplay(artisan.craft, lang), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${BouiraData.findCommuneDisplay(artisan.commune, lang)} • ${if (artisan.isOnline) s.onlineNow else s.offlineNow}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (artisan.isOnline) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (artisan.ratingCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = HirfaAmber, modifier = Modifier.size(16.dp))
                                    Text("%.1f / 5 (%d)".format(artisan.ratingAvg, artisan.ratingCount), style = MaterialTheme.typography.labelLarge, color = HirfaAmber)
                                }
                            }
                        }
                    }

                    if (artisan.avatarVerificationStatus != VerificationStatus.NONE) {
                        Spacer(Modifier.height(8.dp))
                        VerificationBadge(artisan.avatarVerificationStatus)
                    }
                    if (artisan.bio.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(artisan.bio, style = MaterialTheme.typography.bodyMedium)
                    }

                    if (artisan.facebookUrl.isNotBlank() || artisan.instagramUrl.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (artisan.facebookUrl.isNotBlank()) {
                                OutlinedButton(onClick = { MediaAndIntents.openSafeExternalUrl(context, artisan.facebookUrl) }, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = SocialFacebook, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.openFacebook, color = SocialFacebook)
                                }
                            }
                            if (artisan.instagramUrl.isNotBlank()) {
                                OutlinedButton(onClick = { MediaAndIntents.openSafeExternalUrl(context, artisan.instagramUrl) }, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = SocialInstagram, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.openInstagram, color = SocialInstagram)
                                }
                            }
                        }
                    }

                    if (!isMe) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (artisan.phone.isNotBlank()) {
                                OutlinedButton(onClick = { MediaAndIntents.openDialer(context, artisan.phone) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.call)
                                }
                            }
                            Button(onClick = onChat, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.chat)
                            }
                        }
                    }
                }
            }

            // Private 48h defense window (VISIBLE ONLY to the artisan himself!)
            if (isMe && artisan.banStatus == BanStatus.UNDER_REVIEW) {
                item(key = "private_defense") {
                    Surface(color = StatusWarningSoft, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(s.defenseWindowTitle, style = MaterialTheme.typography.titleMedium, color = StatusWarning)
                            Spacer(Modifier.height(4.dp))
                            Text(s.defenseWindowDesc, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = defenseText,
                                onValueChange = { defenseText = it },
                                label = { Text(s.defenseStatementLabel) },
                                minLines = 2,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = { onUpdateDefenseStatement(defenseText) }, shape = RoundedCornerShape(10.dp)) {
                                Text(s.save)
                            }
                        }
                    }
                }
            }

            // Public defense statement if artisan published one
            if (artisan.defenseStatement.isNotBlank() && !isMe) {
                item(key = "public_defense") {
                    HirfaCard {
                        Text(s.defenseStatementLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(artisan.defenseStatement, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Ban status banners (automatic fair system — no admin panel)
            if (artisan.banStatus == BanStatus.TEMP_BANNED || artisan.banStatus == BanStatus.PERM_BANNED) {
                item(key = "banned") {
                    Surface(color = StatusErrorSoft, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (artisan.banStatus == BanStatus.PERM_BANNED) s.permBannedMsg else s.tempBannedMsg,
                            color = StatusError,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Reviews Header
            item(key = "reviews_header") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.reviewsTitle, style = MaterialTheme.typography.titleLarge)
                    if (!isMe) {
                        Button(onClick = { showReviewDialog = true }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.addReviewBtn)
                        }
                    }
                }
            }

            items(reviews, key = { it.id }) { rev ->
                HirfaCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(rev.reviewerName, style = MaterialTheme.typography.titleSmall)
                        Row {
                            repeat(5) { idx ->
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (idx < rev.rating) HirfaAmber else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    if (rev.reason.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(BouiraData.findEthicsLabel(rev.reason, lang), style = MaterialTheme.typography.labelSmall, color = StatusError)
                    }
                    if (rev.comment.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (rev.artisanReply.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("${s.reply}: ${rev.artisanReply}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                    } else if (isMe) {
                        TextButton(onClick = { replyTarget = rev }) { Text(s.reply) }
                    }
                }
            }

            if (artisanListings.isNotEmpty()) {
                item(key = "gallery_title") {
                    Text(s.tabShowcases, style = MaterialTheme.typography.titleLarge)
                }
                items(artisanListings, key = { it.id }) { l ->
                    ListingCard(
                        item = l,
                        isMine = isMe,
                        onOpenArtisan = {},
                        onLike = {},
                        onOpenComments = {},
                        onCall = { MediaAndIntents.openDialer(context, artisan.phone) },
                        onChat = onChat,
                        onEdit = {},
                        onDelete = {}
                    )
                }
            }
        }
    }

    if (showReviewDialog) {
        var rating by remember { mutableIntStateOf(5) }
        var reason by remember { mutableStateOf("") }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text(s.addReviewBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(Icons.Rounded.Star, contentDescription = "$star", tint = if (star <= rating) HirfaAmber else MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                    if (rating <= 2) {
                        Text(s.reviewReasonLabel, style = MaterialTheme.typography.labelSmall, color = StatusError)
                        Column {
                            BouiraData.ethicsCriteria.forEach { crit ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = reason == crit.id, onClick = { reason = crit.id })
                                    Text(crit.label(lang), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text(s.reviewCommentLabel) },
                        minLines = 2,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rating >= 3 || (reason.isNotBlank() && comment.trim().length >= 5),
                    onClick = { onSubmitReview(rating, reason, comment); showReviewDialog = false }
                ) { Text(s.send) }
            },
            dismissButton = { TextButton(onClick = { showReviewDialog = false }) { Text(s.cancel) } }
        )
    }

    replyTarget?.let { target ->
        var replyText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text(s.reply) },
            text = {
                OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text(s.defenseStatementLabel) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = { if (replyText.isNotBlank()) onReplyToReview(target.id, replyText); replyTarget = null }) { Text(s.send) }
            },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text(s.cancel) } }
        )
    }
}
