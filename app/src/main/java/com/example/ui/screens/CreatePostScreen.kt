package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.CategoryPickerBottomSheet
import com.example.ui.components.CommunePickerBottomSheet
import com.example.ui.components.HirfaCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalHirfaStrings
import kotlinx.coroutines.launch

@Composable
fun CreatePostScreen(
    myProfile: UserProfile?,
    editingListing: Listing? = null,
    onLoadDraft: suspend () -> PostDraft?,
    onSaveDraft: (PostDraft) -> Unit,
    onPublish: (
        existingId: String?,
        type: ListingType,
        title: String,
        description: String,
        category: String,
        commune: String,
        priceLabel: String,
        fbRaw: String,
        igRaw: String,
        mediaUri: Uri?,
        mediaType: MediaType,
        existingMediaUrl: String,
        existingMediaLocalPath: String,
        pledgedReal: Boolean,
        onResult: (Boolean) -> Unit
    ) -> Unit,
    onCancelEdit: (() -> Unit)? = null
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var type by remember(editingListing) { mutableStateOf(editingListing?.type ?: ListingType.SHOWCASE) }
    var title by remember(editingListing) { mutableStateOf(editingListing?.title ?: "") }
    var desc by remember(editingListing) { mutableStateOf(editingListing?.description ?: "") }
    var category by remember(editingListing) { mutableStateOf(editingListing?.category ?: myProfile?.craft?.ifBlank { "plumbing" } ?: "plumbing") }
    var commune by remember(editingListing) { mutableStateOf(editingListing?.commune ?: myProfile?.commune ?: "البويرة") }
    var price by remember(editingListing) { mutableStateOf(editingListing?.priceLabel ?: "") }
    var fb by remember(editingListing) { mutableStateOf(editingListing?.facebookUrl ?: myProfile?.facebookUrl ?: "") }
    var ig by remember(editingListing) { mutableStateOf(editingListing?.instagramUrl ?: myProfile?.instagramUrl ?: "") }

    var pickedUri by remember(editingListing) { mutableStateOf<Uri?>(null) }
    var mediaType by remember(editingListing) { mutableStateOf(editingListing?.mediaType ?: MediaType.NONE) }
    var pledgedReal by remember(editingListing) { mutableStateOf(editingListing?.isRealMediaPledged ?: false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var submitting by remember { mutableStateOf(false) }

    var showCommuneSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { pickedUri = uri; mediaType = MediaType.PHOTO }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { pickedUri = uri; mediaType = MediaType.VIDEO }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && cameraTempUri != null) { pickedUri = cameraTempUri; mediaType = MediaType.PHOTO }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (editingListing != null) s.edit else s.createPostTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (onCancelEdit != null) {
                TextButton(onClick = onCancelEdit) { Text(s.cancel) }
            } else {
                TextButton(onClick = {
                    scope.launch {
                        onLoadDraft()?.let { d ->
                            type = d.type; title = d.title; desc = d.description
                            category = d.category; commune = d.commune; price = d.priceLabel
                            fb = d.facebookUrl; ig = d.instagramUrl
                        }
                    }
                }) { Text(s.loadDraft) }
            }
        }

        // Showcase vs Request
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = type == ListingType.SHOWCASE,
                onClick = { type = ListingType.SHOWCASE },
                label = { Text(s.tabShowcases) },
                leadingIcon = { Icon(Icons.Rounded.Handyman, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = type == ListingType.REQUEST,
                onClick = { type = ListingType.REQUEST },
                label = { Text(s.tabRequests) },
                leadingIcon = { Icon(Icons.Rounded.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        HirfaCard {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(s.postTitleLabel) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("post_title_input")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text(s.postDescLabel) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("post_desc_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { showCommuneSheet = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(BouiraData.findCommuneDisplay(commune, lang), maxLines = 1)
                }
                OutlinedButton(onClick = { showCategorySheet = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(BouiraData.findCategoryDisplay(category, lang), maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = price,
                onValueChange = { price = it },
                label = { Text(s.postPriceLabel) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Real Media Picker (Mandatory real photo/video for artisan showcases — ZERO AI)
        HirfaCard {
            Text(
                if (type == ListingType.SHOWCASE) {
                    if (lang == AppLanguage.FR) "Photo / Vidéo réelle obligatoire" else "صورة أو فيديو حقيقي من الهاتف (إلزامي)"
                } else {
                    if (lang == AppLanguage.FR) "Photo / Vidéo (optionnel)" else "صورة أو فيديو توضيحي (اختياري)"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val uri = MediaAndIntents.createCameraImageUri(context, "hirfa_work")
                        cameraTempUri = uri
                        cameraLauncher.launch(uri)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.capturePhoto, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.pickPhoto, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.pickVideo, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }

            val preview = pickedUri ?: editingListing?.displayMedia?.takeIf { it.isNotBlank() }
            if (preview != null) {
                Spacer(Modifier.height(10.dp))
                AsyncImage(
                    model = preview,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                )
            }

            if (type == ListingType.SHOWCASE) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pledgedReal, onCheckedChange = { pledgedReal = it }, modifier = Modifier.testTag("real_media_pledge_checkbox"))
                    Text(s.realMediaPledge, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Social Links (Facebook & Instagram)
        HirfaCard {
            OutlinedTextField(
                value = fb,
                onValueChange = { fb = it },
                label = { Text(s.fbLinkLabel) },
                leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = ig,
                onValueChange = { ig = it },
                label = { Text(s.igLinkLabel) },
                leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (editingListing == null) {
                OutlinedButton(
                    onClick = { onSaveDraft(PostDraft(type = type, title = title, description = desc, category = category, commune = commune, priceLabel = price, facebookUrl = fb, instagramUrl = ig)) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(s.saveDraft)
                }
            }
            Button(
                onClick = {
                    val hasMedia = pickedUri != null || !editingListing?.displayMedia.isNullOrBlank()
                    if (title.trim().length < 3) return@Button
                    if (type == ListingType.SHOWCASE && (!hasMedia || !pledgedReal)) return@Button
                    submitting = true
                    onPublish(
                        editingListing?.id, type, title, desc, category, commune, price, fb, ig,
                        pickedUri, if (mediaType == MediaType.NONE && editingListing != null) editingListing.mediaType else mediaType,
                        editingListing?.mediaUrl ?: "", editingListing?.mediaLocalPath ?: "",
                        pledgedReal
                    ) { ok ->
                        submitting = false
                        if (ok && editingListing == null) {
                            title = ""; desc = ""; price = ""; pickedUri = null; mediaType = MediaType.NONE; pledgedReal = false
                        }
                    }
                },
                enabled = !submitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("publish_post_button")
            ) {
                if (submitting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text(if (editingListing != null) s.save else s.publish, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showCommuneSheet) {
        CommunePickerBottomSheet(commune, allowAll = false, onSelect = { if (it != null) commune = it }, onDismiss = { showCommuneSheet = false })
    }
    if (showCategorySheet) {
        CategoryPickerBottomSheet(category, allowAll = false, onSelect = { if (it != null) category = it }, onDismiss = { showCategorySheet = false })
    }
}
