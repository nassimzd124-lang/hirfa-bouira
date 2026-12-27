package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.HirfaViewModel
import com.example.viewmodel.MainTab

class MainActivity : ComponentActivity() {
    private var vmRef: HirfaViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: HirfaViewModel = viewModel()
            vmRef = vm

            val language by vm.language.collectAsStateWithLifecycle()
            val darkMode by vm.darkMode.collectAsStateWithLifecycle()
            val session by vm.session.collectAsStateWithLifecycle()

            HirfaTheme(darkTheme = darkMode, language = language) {
                if (session == null) {
                    val loading by vm.authLoading.collectAsStateWithLifecycle()
                    val error by vm.authError.collectAsStateWithLifecycle()
                    val info by vm.authMessage.collectAsStateWithLifecycle()
                    val otpSent by vm.otpSent.collectAsStateWithLifecycle()
                    val showResend by vm.showResendConfirmation.collectAsStateWithLifecycle()
                    AuthScreen(
                        loading = loading,
                        error = error,
                        info = info,
                        otpSent = otpSent,
                        showResendConfirmation = showResend,
                        onSignIn = vm::signIn,
                        onSignUp = vm::signUp,
                        onSendOtp = vm::sendOtp,
                        onVerifyOtp = vm::verifyOtp,
                        onResendConfirmation = vm::resendConfirmation,
                        onResetOtp = vm::resetOtpFlow,
                        onToggleLanguage = vm::toggleLanguage,
                        onClearFeedback = vm::clearAuthFeedback
                    )
                } else {
                    HirfaMainScaffold(vm = vm, session = session!!)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vmRef?.setPresence(true)
    }

    override fun onStop() {
        vmRef?.setPresence(false)
        super.onStop()
    }
}

@Composable
private fun HirfaMainScaffold(vm: HirfaViewModel, session: AuthSession) {
    val s = LocalHirfaStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val syncSummary by vm.syncSummary.collectAsStateWithLifecycle()
    val myProfile by vm.myProfile.collectAsStateWithLifecycle()
    val allListings by vm.allListings.collectAsStateWithLifecycle()
    val feedListings by vm.filteredFeedListings.collectAsStateWithLifecycle()
    val feedType by vm.feedType.collectAsStateWithLifecycle()
    val selectedCommune by vm.selectedCommune.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val exploreQuery by vm.exploreQuery.collectAsStateWithLifecycle()
    val artisans by vm.filteredArtisans.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val blockedUsers by vm.blockedUsers.collectAsStateWithLifecycle()
    val avatarChecking by vm.avatarChecking.collectAsStateWithLifecycle()
    val darkMode by vm.darkMode.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    val selectedArtisanId by vm.selectedArtisanId.collectAsStateWithLifecycle()
    val activeThread by vm.activeThread.collectAsStateWithLifecycle()
    val commentsListingId by vm.commentsListingId.collectAsStateWithLifecycle()
    val editingListing by vm.editingListing.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    // Live cross-municipality chat polling (4s while inside a chat, 10s on Messages tab)
    LaunchedEffect(activeThread?.id) {
        val t = activeThread ?: return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(4_000)
            vm.refreshActiveChat(t)
        }
    }
    LaunchedEffect(activeTab) {
        if (activeTab == MainTab.MESSAGES) {
            while (true) {
                vm.refreshThreads()
                kotlinx.coroutines.delay(10_000)
            }
        }
    }

    // Secondary full-screen routes (BackHandler inside each screen)
    activeThread?.let { selectedThread ->
        val liveThread = threads.firstOrNull { it.id == selectedThread.id || it.otherUserId == selectedThread.otherUserId } ?: selectedThread
        val msgs by remember(liveThread.id) { vm.repo.observeMessages(liveThread.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val isBlockedByMe = blockedUsers.any { it.blockedId == liveThread.otherUserId }
        ChatConversationScreen(
            thread = liveThread.copy(isBlockedByMe = isBlockedByMe),
            messages = msgs,
            myUserId = session.userId,
            onBack = vm::closeThread,
            onSendText = { vm.sendTextMessage(liveThread, it) },
            onSendVoice = { file, dur -> vm.sendVoiceMessage(liveThread, file, dur) },
            onSendLocation = { lat, lng, label -> vm.sendLocationMessage(liveThread, lat, lng, label) },
            onDeleteForMe = vm::deleteMessageForMe,
            onDeleteForEveryone = vm::deleteMessageForEveryone,
            onBlockToggle = {
                if (isBlockedByMe) vm.unblockUser(liveThread.otherUserId)
                else vm.blockUser(liveThread.otherUserId, liveThread.otherUserName, liveThread.otherUserCommune)
            },
            onShowToast = vm::showToast
        )
        return
    }

    selectedArtisanId?.let { aid ->
        val artisan by remember(aid) { vm.repo.observeProfile(aid) }.collectAsStateWithLifecycle(initialValue = null)
        val reviews by remember(aid) { vm.repo.observeReviews(aid) }.collectAsStateWithLifecycle(initialValue = emptyList())
        val isBlockedByMe = blockedUsers.any { it.blockedId == aid }
        if (artisan != null) {
            ArtisanProfileScreen(
                artisan = artisan!!,
                artisanListings = allListings.filter { it.authorId == aid },
                reviews = reviews,
                myUserId = session.userId,
                isBlockedByMe = isBlockedByMe,
                onBack = vm::closeArtisan,
                onChat = { vm.openChatWith(artisan!!.id, artisan!!.fullName, artisan!!.commune, artisan!!.phone) },
                onBlockToggle = {
                    if (isBlockedByMe) vm.unblockUser(aid)
                    else vm.blockUser(aid, artisan!!.fullName, artisan!!.commune)
                },
                onSubmitReview = { rating, reason, comment -> vm.submitReview(aid, rating, reason, comment) },
                onReplyToReview = { revId, reply -> vm.replyToReview(revId, aid, reply) },
                onUpdateDefenseStatement = { stmt ->
                    val p = artisan!!
                    vm.updateMyProfile(p.fullName, p.phone, p.role, p.commune, p.craft, p.bio, p.facebookUrl, p.instagramUrl, stmt)
                }
            )
            return
        }
    }

    editingListing?.let { edit ->
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { pad ->
            Box(Modifier.padding(pad)) {
                CreatePostScreen(
                    myProfile = myProfile,
                    editingListing = edit,
                    onLoadDraft = vm::loadDraft,
                    onSaveDraft = vm::saveDraft,
                    onPublish = { exId, type, title, desc, cat, com, price, fb, ig, uri, mt, exUrl, exPath, pledge, cb ->
                        vm.publishListing(exId, type, title, desc, cat, com, price, fb, ig, uri, mt, exUrl, exPath, pledge) { ok ->
                            cb(ok)
                            if (ok) vm.closeEditListing()
                        }
                    },
                    onCancelEdit = vm::closeEditListing
                )
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                listOf(
                    Triple(MainTab.HOME, s.navHome, if (activeTab == MainTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home),
                    Triple(MainTab.EXPLORE, s.navExplore, if (activeTab == MainTab.EXPLORE) Icons.Rounded.Explore else Icons.Outlined.Explore),
                    Triple(MainTab.CREATE, s.navCreate, Icons.Rounded.AddCircle),
                    Triple(MainTab.MESSAGES, s.navMessages, if (activeTab == MainTab.MESSAGES) Icons.Rounded.Chat else Icons.Outlined.Chat),
                    Triple(MainTab.PROFILE, s.navProfile, if (activeTab == MainTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.Person)
                ).forEach { (tab, label, icon) ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { vm.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(if (tab == MainTab.CREATE) 28.dp else 22.dp)) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                MainTab.HOME -> HomeFeedScreen(
                    listings = feedListings,
                    feedType = feedType,
                    selectedCommune = selectedCommune,
                    selectedCategory = selectedCategory,
                    myUserId = session.userId,
                    syncSummary = syncSummary,
                    onFeedTypeChange = vm::setFeedType,
                    onSelectCommune = vm::selectCommune,
                    onSelectCategory = vm::selectCategory,
                    onSyncNow = vm::syncNow,
                    onRetryFailed = vm::retryFailedSync,
                    onLike = vm::toggleLike,
                    onOpenComments = vm::openComments,
                    onOpenArtisan = vm::openArtisan,
                    onChat = { item -> vm.openChatWith(item.authorId, item.authorName, item.commune, item.authorPhone) },
                    onEdit = vm::openEditListing,
                    onDelete = vm::deleteListing,
                    onCreateClick = { vm.selectTab(MainTab.CREATE) }
                )
                MainTab.EXPLORE -> ExploreScreen(
                    artisans = artisans,
                    query = exploreQuery,
                    selectedCommune = selectedCommune,
                    selectedCategory = selectedCategory,
                    onQueryChange = vm::updateExploreQuery,
                    onSelectCommune = vm::selectCommune,
                    onSelectCategory = vm::selectCategory,
                    onOpenArtisan = vm::openArtisan,
                    onChat = { p -> vm.openChatWith(p.id, p.fullName, p.commune, p.phone) }
                )
                MainTab.CREATE -> CreatePostScreen(
                    myProfile = myProfile,
                    onLoadDraft = vm::loadDraft,
                    onSaveDraft = vm::saveDraft,
                    onPublish = vm::publishListing
                )
                MainTab.MESSAGES -> MessagesListScreen(
                    threads = threads,
                    onOpenThread = vm::openThread
                )
                MainTab.PROFILE -> ProfileSettingsScreen(
                    session = session,
                    profile = myProfile,
                    myListings = allListings.filter { it.authorId == session.userId },
                    blockedUsers = blockedUsers,
                    syncSummary = syncSummary,
                    avatarChecking = avatarChecking,
                    darkMode = darkMode,
                    onToggleLanguage = vm::toggleLanguage,
                    onSetDarkMode = vm::setDarkMode,
                    onSyncNow = vm::syncNow,
                    onRetryFailed = vm::retryFailedSync,
                    onUploadAvatar = vm::uploadAvatar,
                    onSubmitLivenessSelfie = vm::submitLivenessSelfie,
                    onUpdateProfile = { name, phone, role, commune, craft, bio, fb, ig ->
                        vm.updateMyProfile(name, phone, role, commune, craft, bio, fb, ig, null)
                    },
                    onEditListing = vm::openEditListing,
                    onDeleteListing = vm::deleteListing,
                    onUnblockUser = vm::unblockUser,
                    onExportBackupJson = vm::exportBackupJson,
                    onImportBackupJson = vm::importBackupJson,
                    onSignOut = vm::signOut
                )
            }
        }
    }

    commentsListingId?.let { lid ->
        val comments by remember(lid) { vm.repo.observeComments(lid) }.collectAsStateWithLifecycle(initialValue = emptyList())
        CommentsBottomSheet(
            comments = comments,
            myUserId = session.userId,
            onAdd = { body, replyTo -> vm.addComment(lid, body, replyTo) },
            onDelete = vm::deleteComment,
            onMessageAuthor = { c ->
                vm.closeComments()
                vm.openChatWith(c.authorId, c.authorName, "البويرة", "")
            },
            onDismiss = vm::closeComments
        )
    }
}
