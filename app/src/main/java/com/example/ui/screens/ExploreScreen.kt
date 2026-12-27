package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ExploreScreen(
    artisans: List<UserProfile>,
    query: String,
    selectedCommune: String?,
    selectedCategory: String?,
    onQueryChange: (String) -> Unit,
    onSelectCommune: (String?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onOpenArtisan: (String) -> Unit,
    onChat: (UserProfile) -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    var showCommuneSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(s.navExplore, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(s.chooseCommuneSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(s.searchArtisansPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = s.close)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("explore_search_input")
            )
        }

        // Default ALL municipalities filter chips + easy reset
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "all_communes_chip") {
                FilterChip(
                    selected = selectedCommune.isNullOrBlank(),
                    onClick = { onSelectCommune(null) },
                    label = { Text(s.allCommunes) },
                    leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            item(key = "pick_commune") {
                FilterChip(
                    selected = !selectedCommune.isNullOrBlank(),
                    onClick = { showCommuneSheet = true },
                    label = {
                        Text(if (selectedCommune.isNullOrBlank()) s.bouiraProvince else BouiraData.findCommuneDisplay(selectedCommune, lang))
                    },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            item(key = "pick_category") {
                FilterChip(
                    selected = !selectedCategory.isNullOrBlank(),
                    onClick = { showCategorySheet = true },
                    label = {
                        Text(if (selectedCategory.isNullOrBlank()) s.allCategories else BouiraData.findCategoryDisplay(selectedCategory, lang))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Handyman, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (artisans.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.SearchOff,
                title = s.emptyExploreTitle,
                subtitle = s.emptyExploreSub,
                actionLabel = s.allCommunes,
                onAction = { onSelectCommune(null); onSelectCategory(null); onQueryChange("") },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(artisans, key = { it.id }) { p ->
                    HirfaCard(modifier = Modifier.clickable { onOpenArtisan(p.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatar(p.avatarUrl, p.fullName, isOnline = p.isOnline, size = 54.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(p.fullName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (p.livenessVerified) {
                                        Icon(Icons.Rounded.Verified, contentDescription = s.livenessBadge, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    BouiraData.findCategoryDisplay(p.craft, lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(BouiraData.findCommuneDisplay(p.commune, lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (p.ratingCount > 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = HirfaAmber, modifier = Modifier.size(14.dp))
                                            Text("%.1f (%d)".format(p.ratingAvg, p.ratingCount), style = MaterialTheme.typography.labelSmall, color = HirfaAmber)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (p.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { MediaAndIntents.openDialer(context, p.phone) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.call)
                                }
                            }
                            Button(
                                onClick = { onChat(p) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.chat)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCommuneSheet) {
        CommunePickerBottomSheet(selectedCommune, allowAll = true, onSelect = onSelectCommune, onDismiss = { showCommuneSheet = false })
    }
    if (showCategorySheet) {
        CategoryPickerBottomSheet(selectedCategory, allowAll = true, onSelect = onSelectCategory, onDismiss = { showCategorySheet = false })
    }
}
