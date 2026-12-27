package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ProfileSettingsScreen(
    session: AuthSession,
    profile: UserProfile?,
    myListings: List<Listing>,
    blockedUsers: List<BlockedUser>,
    syncSummary: SyncSummary,
    avatarChecking: Boolean,
    darkMode: Boolean,
    onToggleLanguage: () -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    onUploadAvatar: (Uri, Boolean) -> Unit,
    onSubmitLivenessSelfie: (Uri) -> Unit,
    onUpdateProfile: (String, String, UserRole, String, String, String, String, String) -> Unit,
    onEditListing: (Listing) -> Unit,
    onDeleteListing: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var avatarTempUri by remember { mutableStateOf<Uri?>(null) }
    var selfieTempUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadAvatar(uri, false)
    }
    val avatarCam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && avatarTempUri != null) onUploadAvatar(avatarTempUri!!, true)
    }
    val selfieCam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && selfieTempUri != null) onSubmitLivenessSelfie(selfieTempUri!!)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!raw.isNullOrBlank()) onImportBackupJson(raw)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(s.navProfile, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)

        // 100% Free Forever Status Badge (ZERO payments / trials / paywalls!)
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(s.freeForeverBadge, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(s.freeForeverDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        // User Card + Real Profile Photo Upload & Anti-AI Gate
        HirfaCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                UserAvatar(
                    urlOrPath = profile?.avatarUrl.orEmpty(),
                    name = profile?.fullName.orEmpty().ifBlank { session.email },
                    isOnline = !session.isOfflineGuest,
                    size = 66.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            profile?.fullName.orEmpty().ifBlank { session.email.ifBlank { if (lang == AppLanguage.FR) "Visiteur hors ligne" else "زائر محلي" } },
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (profile?.livenessVerified == true) {
                            Icon(Icons.Rounded.Verified, contentDescription = s.livenessBadge, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        "${BouiraData.findCommuneDisplay(profile?.commune ?: "البويرة", lang)} • ${if (profile?.role == UserRole.ARTISAN) s.roleArtisan else s.roleCustomer}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (session.email.isNotBlank()) {
                        Text(session.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                    Icon(Icons.Rounded.Edit, contentDescription = s.editProfileTitle)
                }
            }

            if (avatarChecking) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(s.avatarChecking, style = MaterialTheme.typography.bodySmall)
                }
            } else if (profile != null && profile.avatarVerificationStatus != VerificationStatus.NONE) {
                Spacer(Modifier.height(8.dp))
                VerificationBadge(profile.avatarVerificationStatus)
                if (profile.avatarVerificationNote.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(profile.avatarVerificationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.pickPhoto, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = {
                        val uri = MediaAndIntents.createCameraImageUri(context, "hirfa_avatar")
                        avatarTempUri = uri
                        avatarCam.launch(uri)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.capturePhoto, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (profile?.role == UserRole.ARTISAN && !profile.livenessVerified) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        val uri = MediaAndIntents.createCameraImageUri(context, "hirfa_selfie")
                        selfieTempUri = uri
                        selfieCam.launch(uri)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.verifySelfieBtn)
                }
            }
        }

        // Sync Status Card
        HirfaCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.syncStatusTitle, style = MaterialTheme.typography.titleMedium)
                SyncStateChip(
                    when {
                        syncSummary.failedCount > 0 -> SyncState.FAILED
                        syncSummary.pendingCount > 0 -> SyncState.PENDING
                        else -> SyncState.SYNCED
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${if (syncSummary.isOnline) s.onlineNow else s.syncOffline} • ${s.syncPending}: ${syncSummary.pendingCount} • ${s.syncFailed}: ${syncSummary.failedCount}${if (syncSummary.lastSyncTime.isNotBlank()) " • ${syncSummary.lastSyncTime}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSyncNow, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.syncNow)
                }
                if (syncSummary.failedCount > 0) {
                    OutlinedButton(onClick = onRetryFailed, shape = RoundedCornerShape(10.dp)) {
                        Text(s.retryFailed)
                    }
                }
            }
        }

        // Local JSON Backup & Restore (Strictly excludes secrets/tokens/passwords!)
        HirfaCard {
            Text(s.backupSectionTitle, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(s.backupDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("hirfa_bouira_backup.json") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.exportBackup)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.importBackup)
                }
            }
        }

        // My Posts Quick Manager
        if (myListings.isNotEmpty()) {
            HirfaCard {
                Text("${s.myPostsTitle} (${myListings.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                myListings.forEach { l ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(l.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(BouiraData.findCommuneDisplay(l.commune, lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            IconButton(onClick = { onEditListing(l) }) { Icon(Icons.Rounded.Edit, contentDescription = s.edit) }
                            IconButton(onClick = { onDeleteListing(l.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = StatusError) }
                        }
                    }
                }
            }
        }

        // App Preferences (Language, Dark Mode, Blocked Users, Sign Out)
        HirfaCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.languageLabel, style = MaterialTheme.typography.bodyLarge)
                }
                OutlinedButton(onClick = onToggleLanguage, shape = RoundedCornerShape(50)) {
                    Text(if (lang == AppLanguage.AR) "Français" else "العربية")
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.darkModeLabel, style = MaterialTheme.typography.bodyLarge)
                }
                Switch(checked = darkMode, onCheckedChange = onSetDarkMode)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            TextButton(onClick = { showBlockedDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Block, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("${s.blockedUsersTitle} (${blockedUsers.size})")
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.signOutBtn)
            }
        }
    }

    if (showEditDialog && profile != null) {
        var name by remember { mutableStateOf(profile.fullName) }
        var phone by remember { mutableStateOf(profile.phone) }
        var role by remember { mutableStateOf(profile.role) }
        var commune by remember { mutableStateOf(profile.commune) }
        var craft by remember { mutableStateOf(profile.craft.ifBlank { "plumbing" }) }
        var bio by remember { mutableStateOf(profile.bio) }
        var fb by remember { mutableStateOf(profile.facebookUrl) }
        var ig by remember { mutableStateOf(profile.instagramUrl) }
        var pickCommune by remember { mutableStateOf(false) }
        var pickCraft by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(s.editProfileTitle) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.fullNameLabel) }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phoneLabel) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = role == UserRole.CUSTOMER, onClick = { role = UserRole.CUSTOMER }, label = { Text(s.roleCustomer) })
                        FilterChip(selected = role == UserRole.ARTISAN, onClick = { role = UserRole.ARTISAN }, label = { Text(s.roleArtisan) })
                    }
                    OutlinedButton(onClick = { pickCommune = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(BouiraData.findCommuneDisplay(commune, lang))
                    }
                    if (role == UserRole.ARTISAN) {
                        OutlinedButton(onClick = { pickCraft = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(BouiraData.findCategoryDisplay(craft, lang))
                        }
                    }
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text(s.postDescLabel) }, minLines = 2)
                    OutlinedTextField(value = fb, onValueChange = { fb = it }, label = { Text(s.fbLinkLabel) }, singleLine = true)
                    OutlinedTextField(value = ig, onValueChange = { ig = it }, label = { Text(s.igLinkLabel) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateProfile(name, phone, role, commune, if (role == UserRole.ARTISAN) craft else "", bio, fb, ig); showEditDialog = false }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(s.cancel) } }
        )

        if (pickCommune) CommunePickerBottomSheet(commune, allowAll = false, onSelect = { if (it != null) commune = it }, onDismiss = { pickCommune = false })
        if (pickCraft) CategoryPickerBottomSheet(craft, allowAll = false, onSelect = { if (it != null) craft = it }, onDismiss = { pickCraft = false })
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text(s.blockedUsersTitle) },
            text = {
                if (blockedUsers.isEmpty()) {
                    Text(if (lang == AppLanguage.FR) "Aucun utilisateur bloqué." else "لا يوجد مستخدمون محظورون.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        blockedUsers.forEach { b ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(b.blockedName)
                                TextButton(onClick = { onUnblockUser(b.blockedId) }) { Text(s.unblockUser) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBlockedDialog = false }) { Text(s.close) } }
        )
    }
}
