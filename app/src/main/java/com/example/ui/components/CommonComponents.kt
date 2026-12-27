package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.theme.*
import java.io.File

/**
 * Hairline flat card optimized for 60fps on 2-3GB RAM budget Android phones
 * (no Gaussian blurs, no heavy drop shadows).
 */
@Composable
fun HirfaCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun SyncStateChip(
    syncState: SyncState,
    modifier: Modifier = Modifier
) {
    val s = LocalHirfaStrings.current
    val (bg, fg, label, icon) = when (syncState) {
        SyncState.SYNCED -> Quad(StatusSuccessSoft, StatusSuccess, s.syncSynced, Icons.Rounded.CloudDone)
        SyncState.PENDING -> Quad(StatusWarningSoft, StatusWarning, s.syncPending, Icons.Rounded.Schedule)
        SyncState.FAILED -> Quad(StatusErrorSoft, StatusError, s.syncFailed, Icons.Rounded.ErrorOutline)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
fun VerificationBadge(
    status: VerificationStatus,
    modifier: Modifier = Modifier
) {
    val s = LocalHirfaStrings.current
    if (status == VerificationStatus.NONE) return
    val (bg, fg, label, icon) = when (status) {
        VerificationStatus.VERIFIED -> Quad(HirfaTealSoft, HirfaTeal, s.realMediaBadge, Icons.Rounded.Verified)
        VerificationStatus.NEEDS_REVIEW -> Quad(StatusWarningSoft, StatusWarning, s.needsReviewBadge, Icons.Rounded.Visibility)
        VerificationStatus.REJECTED_AI -> Quad(StatusErrorSoft, StatusError, s.rejectedAiBadge, Icons.Rounded.Block)
        VerificationStatus.NONE -> return
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun UserAvatar(
    urlOrPath: String,
    name: String,
    isOnline: Boolean = false,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val model: Any? = remember(urlOrPath) {
        when {
            urlOrPath.isBlank() -> null
            urlOrPath.startsWith("http") -> urlOrPath
            urlOrPath.startsWith("content://") -> urlOrPath
            else -> File(urlOrPath).takeIf { it.exists() }
        }
    }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = name.trim().take(1).ifBlank { "ح" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(OnlineGreen)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun SyncBannerBar(
    summary: SyncSummary,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalHirfaStrings.current
    val showBanner = !summary.isOnline || summary.pendingCount > 0 || summary.failedCount > 0 || summary.isSyncing || summary.lastError.isNotBlank()
    if (!showBanner) return

    val bg = when {
        summary.failedCount > 0 || summary.lastError.isNotBlank() -> StatusErrorSoft
        !summary.isOnline -> StatusWarningSoft
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val fg = when {
        summary.failedCount > 0 || summary.lastError.isNotBlank() -> StatusError
        !summary.isOnline -> StatusWarning
        else -> MaterialTheme.colorScheme.primary
    }
    val text = when {
        summary.isSyncing -> if (LocalAppLanguage.current == AppLanguage.FR) "Synchronisation..." else "جاري المزامنة..."
        summary.failedCount > 0 -> "${s.syncFailed}: ${summary.failedCount}"
        summary.lastError.isNotBlank() -> summary.lastError
        !summary.isOnline -> "${s.syncOffline}${if (summary.pendingCount > 0) " • ${s.syncPending}: ${summary.pendingCount}" else ""}"
        else -> "${s.syncPending}: ${summary.pendingCount}"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (!summary.isOnline) Icons.Rounded.WifiOff else Icons.Rounded.Sync,
                contentDescription = text,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (summary.failedCount > 0) {
            TextButton(onClick = onRetryFailed, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(s.retryFailed, color = fg, style = MaterialTheme.typography.labelLarge)
            }
        } else if (summary.isOnline && !summary.isSyncing) {
            TextButton(onClick = onSyncNow, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(s.syncNow, color = fg, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Fixed Bouira Communes Picker Sheet:
 * - Zero "دائرة" labels — strictly "ولاية البويرة" / "45 بلدية".
 * - Real-time Arabic/French normalized search filtering immediately at top.
 * - Includes "كل بلديات البويرة" reset option at the very top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunePickerBottomSheet(
    selectedCommune: String?,
    allowAll: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) { BouiraData.filterCommunes(query) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(s.chooseCommuneTitle, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(2.dp))
            Text(s.chooseCommuneSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(s.searchCommunePlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = s.close)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commune_search_input")
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (allowAll && query.isBlank()) {
                    item(key = "all_communes") {
                        val isAll = selectedCommune.isNullOrBlank()
                        CommuneRow(
                            title = s.allCommunes,
                            subtitle = s.bouiraProvince,
                            selected = isAll,
                            onClick = { onSelect(null); onDismiss() }
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(s.noCommuneMatch, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { c ->
                        val isSelected = selectedCommune != null && BouiraData.normalize(selectedCommune) == BouiraData.normalize(c.nameAr)
                        CommuneRow(
                            title = c.displayName(lang),
                            subtitle = if (lang == AppLanguage.FR) "${c.nameAr} • Wilaya de Bouira" else "بلديات البويرة • ولاية البويرة",
                            selected = isSelected,
                            onClick = { onSelect(c.nameAr); onDismiss() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommuneRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerBottomSheet(
    selectedCategory: String?,
    allowAll: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, lang) {
        val norm = BouiraData.normalize(query)
        if (norm.isEmpty()) BouiraData.categories
        else BouiraData.categories.filter {
            BouiraData.normalize(it.nameAr).contains(norm) || BouiraData.normalize(it.nameFr).contains(norm)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(if (lang == AppLanguage.FR) "Choisir un métier (32)" else "اختر الحرفة (32 حرفة)", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (lang == AppLanguage.FR) "Rechercher un métier..." else "ابحث باسم الحرفة...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                if (allowAll && query.isBlank()) {
                    item(key = "all_cats") {
                        CommuneRow(
                            title = s.allCategories,
                            subtitle = s.bouiraProvince,
                            selected = selectedCategory.isNullOrBlank(),
                            onClick = { onSelect(null); onDismiss() }
                        )
                    }
                }
                items(filtered, key = { it.id }) { cat ->
                    CommuneRow(
                        title = cat.displayName(lang),
                        subtitle = if (lang == AppLanguage.FR) cat.nameAr else cat.nameFr,
                        selected = selectedCategory == cat.id,
                        onClick = { onSelect(cat.id); onDismiss() }
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                Text(actionLabel)
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
