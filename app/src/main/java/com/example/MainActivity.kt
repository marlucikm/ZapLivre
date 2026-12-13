package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.calls.CallCoordinator
import com.example.calls.CallNotificationHelper
import com.example.calls.CallPhase
import com.example.ui.ZapViewModel
import com.example.ui.components.ActiveCallTopBanner
import com.example.ui.screens.ActiveCallFullScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.GroupManagementScreen
import com.example.ui.screens.InAppFloatingCallWidget
import com.example.ui.screens.InAppIncomingCallBanner
import com.example.ui.screens.SettingsProfileScreen
import com.example.ui.screens.StoriesScreen
import com.example.ui.screens.VirtualNumberOnboardingScreen
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapStrings
import com.example.ui.theme.ZapLivreTheme
import com.example.ui.theme.resolveStrings

object ZapRoutes {
    const val MAIN_TABS = "main_tabs"
    const val ONBOARDING_ADD = "onboarding_add"
    const val CHAT_DETAIL = "chat_detail/{chatId}"
    const val GROUP_INFO = "group_info/{chatId}"
    const val SETTINGS = "settings"

    fun chatDetail(chatId: String) = "chat_detail/${Uri.encode(chatId)}"
    fun groupInfo(chatId: String) = "group_info/${Uri.encode(chatId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentExtras(intent)
        setContent {
            ZapLivreRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent?.getBooleanExtra("open_call_screen", false) == true) {
            CallCoordinator.setInAppMinimized(false)
        }
    }
}

@Composable
fun ZapLivreRoot(viewModel: ZapViewModel = viewModel()) {
    val context = LocalContext.current
    val darkOverride by viewModel.darkModeOverride.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = darkOverride ?: systemDark

    val activePhone by viewModel.activePhone.collectAsStateWithLifecycle()
    val activeAccount by viewModel.activeAccount.collectAsStateWithLifecycle()
    val allAccounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val knownContactAccounts by viewModel.knownContactAccounts.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val contactsMap by viewModel.contactsMap.collectAsStateWithLifecycle()
    val blockedByPeers by viewModel.blockedByPeers.collectAsStateWithLifecycle()
    val activeTimeZoneId by viewModel.activeTimeZoneId.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val chats by viewModel.allChatsForActiveUser.collectAsStateWithLifecycle()
    val stories by viewModel.activeStories.collectAsStateWithLifecycle()
    val stickers by viewModel.stickers.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val selectedChat by viewModel.selectedChat.collectAsStateWithLifecycle()
    val selectedChatMessages by viewModel.selectedChatMessages.collectAsStateWithLifecycle()
    val selectedChatScheduled by viewModel.selectedChatScheduled.collectAsStateWithLifecycle()
    val quickReplies by viewModel.quickReplies.collectAsStateWithLifecycle()
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val musicResults by viewModel.musicResults.collectAsStateWithLifecycle()
    val isSearchingMusic by viewModel.isSearchingMusic.collectAsStateWithLifecycle()
    val musicSearchError by viewModel.musicSearchError.collectAsStateWithLifecycle()
    val audioState by viewModel.audioPlayback.state.collectAsStateWithLifecycle()
    val callState by CallCoordinator.callState.collectAsStateWithLifecycle()
    val overlayPrompted by viewModel.overlayPrompted.collectAsStateWithLifecycle()

    var hasNotifPerm by remember { mutableStateOf(CallNotificationHelper.hasNotificationPermission(context)) }
    var hasOverlayPerm by remember { mutableStateOf(CallCoordinator.canDrawOverlays()) }
    var showOverlayPromptDialog by remember { mutableStateOf(false) }
    var inAppWidgetDismissedToBanner by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasNotifPerm = granted
        }
    )

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = {
            hasOverlayPerm = CallCoordinator.canDrawOverlays()
        }
    )

    val screenShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                CallCoordinator.setScreenSharing(true)
                viewModel.emitMessage("Compartilhamento de tela ativado!")
            } else {
                viewModel.emitMessage("Compartilhamento de tela cancelado.")
            }
        }
    )

    fun launchOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        runCatching { overlaySettingsLauncher.launch(intent) }
    }

    fun requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Prompt for notifications and overlay right when user enters the app
    LaunchedEffect(activeAccount?.phoneNumber) {
        if (activeAccount != null) {
            hasNotifPerm = CallNotificationHelper.hasNotificationPermission(context)
            hasOverlayPerm = CallCoordinator.canDrawOverlays()
            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!hasOverlayPerm && !overlayPrompted) {
                viewModel.markOverlayPrompted()
                showOverlayPromptDialog = true
            }
        }
    }

    // Reset in-app widget dismissal when call restarts or opens fullscreen
    LaunchedEffect(callState.callId, callState.isInAppMinimized) {
        if (!callState.isInAppMinimized) {
            inAppWidgetDismissedToBanner = false
        }
    }

    val resolvedStrings = remember(appLanguage) { resolveStrings(appLanguage) }

    CompositionLocalProvider(
        LocalAppTimeZone provides activeTimeZoneId,
        LocalZapStrings provides resolvedStrings
    ) {
    ZapLivreTheme(darkTheme = isDark) {
        val currentAccount = activeAccount
        if (currentAccount == null) {
            VirtualNumberOnboardingScreen(
                existingAccounts = allAccounts,
                onCreateNumber = { country, ddd, num, name, avatar, rawPassword, onSuccess, onError ->
                    viewModel.createVirtualNumber(country, ddd, num, name, avatar, rawPassword, onSuccess, onError)
                },
                onLoginWithPassword = { country, ddd, num, password, onSuccess, onError ->
                    viewModel.loginWithNumberAndPassword(country, ddd, num, password, onSuccess, onError)
                },
                onSelectExistingAccount = { phone -> viewModel.switchAccount(phone) },
                onCancelToApp = null
            )
            return@ZapLivreTheme
        }

        val navController = rememberNavController()
        var selectedTab by remember { mutableIntStateOf(0) }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isMediumOrExpanded = maxWidth >= 600.dp
            val isDesktopTwoPane = maxWidth >= 840.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Persistent top call bar whenever a call is active & minimized
                if (callState.isActiveOrRinging && callState.isInAppMinimized) {
                    Box(modifier = Modifier.statusBarsPadding()) {
                        ActiveCallTopBanner(
                            callState = callState,
                            onReopenCall = { CallCoordinator.setInAppMinimized(false) },
                            onHangUp = { CallCoordinator.hangUp() }
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ZapRoutes.MAIN_TABS
                    ) {
                        composable(ZapRoutes.MAIN_TABS) {
                            val tabItems = listOf(
                                Triple(resolvedStrings.chatsTab, Icons.Filled.Chat, Icons.Outlined.Chat),
                                Triple(resolvedStrings.storiesTab, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
                                Triple(resolvedStrings.callsTab, Icons.Filled.Call, Icons.Outlined.Call)
                            )

                            Scaffold(
                                contentWindowInsets = WindowInsets.navigationBars,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                bottomBar = {
                                    if (!isMediumOrExpanded) {
                                        NavigationBar {
                                            tabItems.forEachIndexed { idx, (label, filled, outlined) ->
                                                NavigationBarItem(
                                                    selected = selectedTab == idx,
                                                    onClick = { selectedTab = idx },
                                                    icon = {
                                                        Icon(
                                                            if (selectedTab == idx) filled else outlined,
                                                            contentDescription = label
                                                        )
                                                    },
                                                    label = { Text(label) },
                                                    modifier = Modifier.testTag("tab_$idx")
                                                )
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (isMediumOrExpanded) {
                                        NavigationRail {
                                            tabItems.forEachIndexed { idx, (label, filled, outlined) ->
                                                NavigationRailItem(
                                                    selected = selectedTab == idx,
                                                    onClick = { selectedTab = idx },
                                                    icon = {
                                                        Icon(
                                                            if (selectedTab == idx) filled else outlined,
                                                            contentDescription = label
                                                        )
                                                    },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.weight(1f)) {
                                        when (selectedTab) {
                                            0 -> {
                                                val openChatAction: (String) -> Unit = { chatId ->
                                                    viewModel.openChat(chatId)
                                                    if (!isDesktopTwoPane) {
                                                        navController.navigate(ZapRoutes.chatDetail(chatId))
                                                    }
                                                }
                                                if (isDesktopTwoPane) {
                                                    Row(modifier = Modifier.fillMaxSize()) {
                                                        Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                                                            ChatsListScreen(
                                                                activeAccount = currentAccount,
                                                                allAccounts = allAccounts,
                                                                knownContacts = knownContactAccounts,
                                                                chats = chats,
                                                                contactsMap = contactsMap,
                                                                blockedByPeers = blockedByPeers,
                                                                needsNotificationPermission = !hasNotifPerm,
                                                                needsOverlayPermission = !hasOverlayPerm,
                                                                onRequestNotifications = ::requestNotifPermission,
                                                                onRequestOverlay = ::launchOverlaySettings,
                                                                resolveName = viewModel::resolveName,
                                                                resolveAvatar = viewModel::resolveAvatar,
                                                                onOpenChat = openChatAction,
                                                                onStartDirectChat = { targetPhone, alias, onOk, onErr ->
                                                                    viewModel.startDirectChat(
                                                                        targetNumber = targetPhone,
                                                                        optionalAlias = alias,
                                                                        onReady = { chatId ->
                                                                            onOk()
                                                                            openChatAction(chatId)
                                                                        },
                                                                        onError = onErr
                                                                    )
                                                                },
                                                                onSaveContactAlias = viewModel::saveContactAlias,
                                                                onUnblockContact = { target -> viewModel.toggleBlockContact(target, false) },
                                                                onCreateGroup = { title, rules, onlyAdmins, avatar, members ->
                                                                    viewModel.createGroup(title, rules, onlyAdmins, avatar, members, openChatAction)
                                                                },
                                                                onSwitchAccount = viewModel::switchAccount,
                                                                onCreateAnotherNumber = {
                                                                    navController.navigate(ZapRoutes.ONBOARDING_ADD)
                                                                },
                                                                onOpenSettings = {
                                                                    navController.navigate(ZapRoutes.SETTINGS)
                                                                },
                                                                onSendBroadcast = viewModel::sendBroadcastMessage,
                                                                onVerifyChatPassword = viewModel::verifyChatPassword
                                                            )
                                                        }
                                                        VerticalDivider()
                                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                            val desktopChat = selectedChat
                                                            if (desktopChat != null) {
                                                                val otherPhone = if (desktopChat.participant1 == currentAccount.phoneNumber) desktopChat.participant2 else desktopChat.participant1
                                                                val isBlocked = !desktopChat.isGroup && (contactsMap[otherPhone]?.isBlocked == true)
                                                                val isBlockedByPeer = !desktopChat.isGroup && (otherPhone in blockedByPeers)
                                                                ChatDetailScreen(
                                                                    chat = desktopChat,
                                                                    messages = selectedChatMessages,
                                                                    allChats = chats,
                                                                    myPhone = currentAccount.phoneNumber,
                                                                    allAccounts = allAccounts,
                                                                    stickers = stickers,
                                                                    scheduledMessages = selectedChatScheduled,
                                                                    quickReplies = quickReplies,
                                                                    audioState = audioState,
                                                                    voiceRecorder = viewModel.voiceRecorder,
                                                                    isBlockedByMe = isBlocked,
                                                                    isBlockedByPeer = isBlockedByPeer,
                                                                    musicResults = musicResults,
                                                                    isSearchingMusic = isSearchingMusic,
                                                                    musicSearchError = musicSearchError,
                                                                    onSearchMusic = viewModel::searchGlobalMusic,
                                                                    showBackButton = false,
                                                                    resolveName = viewModel::resolveName,
                                                                    resolveAvatar = viewModel::resolveAvatar,
                                                                    onBack = { viewModel.closeChat() },
                                                                    onOpenGroupInfo = {
                                                                        navController.navigate(ZapRoutes.groupInfo(desktopChat.chatId))
                                                                    },
                                                                    onSaveContactAlias = viewModel::saveContactAlias,
                                                                    onToggleBlock = viewModel::toggleBlockContact,
                                                                    onBlockAndClearChat = viewModel::blockAndClearChat,
                                                                    onStartCall = viewModel::startCall,
                                                                    onSimulateIncomingCall = viewModel::simulateIncomingCallFrom,
                                                                    onTypingChange = { typing -> viewModel.setTyping(desktopChat.chatId, typing) },
                                                                    onRecordingChange = { rec -> viewModel.setRecording(desktopChat.chatId, rec) },
                                                                    onSendText = { txt, reply, mentions ->
                                                                        viewModel.sendTextOrLinkMessage(desktopChat.chatId, txt, reply, mentions)
                                                                    },
                                                                    onSendMedia = { uri, isVid, cap, reply, internal, isViewOnce ->
                                                                        viewModel.sendPhotoOrVideoMessage(desktopChat.chatId, uri, isVid, cap, reply, internal, isViewOnce)
                                                                    },
                                                                    onOpenViewOnce = viewModel::openViewOnceMedia,
                                                                    onSendDocumentOrAudio = { uri, asAudio, reply ->
                                                                        viewModel.sendDocumentOrPhoneAudio(desktopChat.chatId, uri, asAudio, reply)
                                                                    },
                                                                    onSendVoice = { uri, dur, reply ->
                                                                        viewModel.sendVoiceMessage(desktopChat.chatId, uri, dur, reply)
                                                                    },
                                                                    onSendSticker = { stk, reply ->
                                                                        viewModel.sendStickerMessage(desktopChat.chatId, stk, reply)
                                                                    },
                                                                    onToggleFavoriteSticker = viewModel::toggleFavoriteSticker,
                                                                    onSendLocation = { lat, lon, label, mins, reply ->
                                                                        viewModel.sendLocationMessage(desktopChat.chatId, lat, lon, label, mins, reply)
                                                                    },
                                                                    onSendPoll = { q, opts, multi, reply ->
                                                                        viewModel.sendPollMessage(desktopChat.chatId, q, opts, multi, reply)
                                                                    },
                                                                    onVotePoll = viewModel::votePoll,
                                                                    onToggleReaction = viewModel::toggleReaction,
                                                                    onToggleStar = viewModel::toggleStarMessage,
                                                                    onTogglePinMessage = viewModel::togglePinMessage,
                                                                    onForwardMessage = viewModel::forwardMessage,
                                                                    onUpdateChatPrefs = { pin, mute, disp, wall ->
                                                                        viewModel.updateChatPreferences(desktopChat.chatId, pin, mute, disp, wall)
                                                                    },
                                                                    onLockChat = { pin ->
                                                                        viewModel.lockChatWithPassword(desktopChat.chatId, pin)
                                                                    },
                                                                    onUnlockChat = { pin ->
                                                                        viewModel.unlockChatWithPassword(desktopChat.chatId, pin)
                                                                    },
                                                                    onScheduleMessage = { txt, delaySecs ->
                                                                        viewModel.scheduleMessage(desktopChat.chatId, txt, delaySecs)
                                                                    },
                                                                    onCancelScheduled = viewModel::cancelScheduledMessage,
                                                                    onSaveQuickReply = viewModel::saveQuickReply,
                                                                    onDeleteQuickReply = viewModel::deleteQuickReply,
                                                                    onClearChat = { viewModel.clearChatHistory(desktopChat.chatId) },
                                                                    onEditMessage = viewModel::editMessage,
                                                                    onDeleteForEveryone = viewModel::deleteMessageForEveryone,
                                                                    onDeleteForMe = viewModel::deleteMessageForMe,
                                                                    onToggleAudio = viewModel.audioPlayback::togglePlayPause,
                                                                    onSeekAudio = viewModel.audioPlayback::seekTo,
                                                                    onRewindOrForwardAudio = viewModel.audioPlayback::rewindOrForward,
                                                                    onCycleAudioSpeed = viewModel.audioPlayback::cycleSpeed,
                                                                    onCreateImageSticker = viewModel::createImageSticker,
                                                                    onCreateVideoSticker = viewModel::createVideoSticker,
                                                                    onShowMessage = viewModel::emitMessage
                                                                )
                                                            } else {
                                                                Column(
                                                                    modifier = Modifier.fillMaxSize().padding(32.dp),
                                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                                    verticalArrangement = Arrangement.Center
                                                                ) {
                                                                    Icon(
                                                                        Icons.Filled.DesktopWindows,
                                                                        contentDescription = null,
                                                                        tint = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(64.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.height(14.dp))
                                                                    Text(
                                                                        text = "ZapLivre PC / Tablet",
                                                                        style = MaterialTheme.typography.headlineSmall
                                                                    )
                                                                    Spacer(modifier = Modifier.height(8.dp))
                                                                    Text(
                                                                        text = "Selecione uma conversa ao lado ou pressione Enter no teclado para enviar mensagens.",
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        textAlign = TextAlign.Center
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    ChatsListScreen(
                                                        activeAccount = currentAccount,
                                                        allAccounts = allAccounts,
                                                        knownContacts = knownContactAccounts,
                                                        chats = chats,
                                                        contactsMap = contactsMap,
                                                        blockedByPeers = blockedByPeers,
                                                        needsNotificationPermission = !hasNotifPerm,
                                                        needsOverlayPermission = !hasOverlayPerm,
                                                        onRequestNotifications = ::requestNotifPermission,
                                                        onRequestOverlay = ::launchOverlaySettings,
                                                        resolveName = viewModel::resolveName,
                                                        resolveAvatar = viewModel::resolveAvatar,
                                                        onOpenChat = openChatAction,
                                                        onStartDirectChat = { targetPhone, alias, onOk, onErr ->
                                                            viewModel.startDirectChat(
                                                                targetNumber = targetPhone,
                                                                optionalAlias = alias,
                                                                onReady = { chatId ->
                                                                    onOk()
                                                                    openChatAction(chatId)
                                                                },
                                                                onError = onErr
                                                            )
                                                        },
                                                        onSaveContactAlias = viewModel::saveContactAlias,
                                                        onUnblockContact = { target -> viewModel.toggleBlockContact(target, false) },
                                                        onCreateGroup = { title, rules, onlyAdmins, avatar, members ->
                                                            viewModel.createGroup(title, rules, onlyAdmins, avatar, members, openChatAction)
                                                        },
                                                        onSwitchAccount = viewModel::switchAccount,
                                                        onCreateAnotherNumber = {
                                                            navController.navigate(ZapRoutes.ONBOARDING_ADD)
                                                        },
                                                        onOpenSettings = {
                                                            navController.navigate(ZapRoutes.SETTINGS)
                                                        },
                                                        onSendBroadcast = viewModel::sendBroadcastMessage,
                                                        onVerifyChatPassword = viewModel::verifyChatPassword
                                                    )
                                                }
                                            }
                                            1 -> StoriesScreen(
                                                myPhone = currentAccount.phoneNumber,
                                                knownContacts = knownContactAccounts,
                                                stories = stories,
                                                musicResults = musicResults,
                                                isSearchingMusic = isSearchingMusic,
                                                musicSearchError = musicSearchError,
                                                onSearchMusic = viewModel::searchGlobalMusic,
                                                resolveName = viewModel::resolveName,
                                                resolveAvatar = viewModel::resolveAvatar,
                                                onCreateStory = viewModel::createStory,
                                                onMarkStoryViewed = viewModel::markStoryViewed
                                            )
                                            2 -> CallsTabScreen(
                                                myPhone = currentAccount.phoneNumber,
                                                knownContacts = knownContactAccounts,
                                                callLogs = callLogs,
                                                resolveName = viewModel::resolveName,
                                                resolveAvatar = viewModel::resolveAvatar,
                                                onStartCall = viewModel::startCall,
                                                onSimulateIncomingCall = viewModel::simulateIncomingCallFrom
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        composable(ZapRoutes.ONBOARDING_ADD) {
                            VirtualNumberOnboardingScreen(
                                existingAccounts = allAccounts,
                                onCreateNumber = { country, ddd, num, name, avatar, rawPassword, onSuccess, onError ->
                                    viewModel.createVirtualNumber(
                                        country, ddd, num, name, avatar, rawPassword,
                                        onSuccess = {
                                            onSuccess()
                                            navController.popBackStack()
                                        },
                                        onError = onError
                                    )
                                },
                                onLoginWithPassword = { country, ddd, num, password, onSuccess, onError ->
                                    viewModel.loginWithNumberAndPassword(
                                        country, ddd, num, password,
                                        onSuccess = {
                                            onSuccess()
                                            navController.popBackStack()
                                        },
                                        onError = onError
                                    )
                                },
                                onSelectExistingAccount = { phone ->
                                    viewModel.switchAccount(phone)
                                    navController.popBackStack()
                                },
                                onCancelToApp = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = ZapRoutes.CHAT_DETAIL,
                            arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val chatId = Uri.decode(backStackEntry.arguments?.getString("chatId").orEmpty())
                            LaunchedEffect(chatId) {
                                viewModel.openChat(chatId)
                            }
                            val chat = selectedChat
                            if (chat != null) {
                                val otherPhone = if (chat.participant1 == currentAccount.phoneNumber) chat.participant2 else chat.participant1
                                val isBlocked = !chat.isGroup && (contactsMap[otherPhone]?.isBlocked == true)
                                val isBlockedByPeer = !chat.isGroup && (otherPhone in blockedByPeers)
                                ChatDetailScreen(
                                    chat = chat,
                                    messages = selectedChatMessages,
                                    allChats = chats,
                                    myPhone = currentAccount.phoneNumber,
                                    allAccounts = allAccounts,
                                    stickers = stickers,
                                    scheduledMessages = selectedChatScheduled,
                                    quickReplies = quickReplies,
                                    audioState = audioState,
                                    voiceRecorder = viewModel.voiceRecorder,
                                    isBlockedByMe = isBlocked,
                                    isBlockedByPeer = isBlockedByPeer,
                                    musicResults = musicResults,
                                    isSearchingMusic = isSearchingMusic,
                                    musicSearchError = musicSearchError,
                                    onSearchMusic = viewModel::searchGlobalMusic,
                                    showBackButton = true,
                                    resolveName = viewModel::resolveName,
                                    resolveAvatar = viewModel::resolveAvatar,
                                    onBack = {
                                        viewModel.closeChat()
                                        navController.popBackStack()
                                    },
                                    onOpenGroupInfo = {
                                        navController.navigate(ZapRoutes.groupInfo(chat.chatId))
                                    },
                                    onSaveContactAlias = viewModel::saveContactAlias,
                                    onToggleBlock = viewModel::toggleBlockContact,
                                    onBlockAndClearChat = viewModel::blockAndClearChat,
                                    onStartCall = viewModel::startCall,
                                    onSimulateIncomingCall = viewModel::simulateIncomingCallFrom,
                                    onTypingChange = { typing -> viewModel.setTyping(chat.chatId, typing) },
                                    onRecordingChange = { rec -> viewModel.setRecording(chat.chatId, rec) },
                                    onSendText = { txt, reply, mentions ->
                                        viewModel.sendTextOrLinkMessage(chat.chatId, txt, reply, mentions)
                                    },
                                    onSendMedia = { uri, isVid, cap, reply, internal, isViewOnce ->
                                        viewModel.sendPhotoOrVideoMessage(chat.chatId, uri, isVid, cap, reply, internal, isViewOnce)
                                    },
                                    onOpenViewOnce = viewModel::openViewOnceMedia,
                                    onSendDocumentOrAudio = { uri, asAudio, reply ->
                                        viewModel.sendDocumentOrPhoneAudio(chat.chatId, uri, asAudio, reply)
                                    },
                                    onSendVoice = { uri, dur, reply ->
                                        viewModel.sendVoiceMessage(chat.chatId, uri, dur, reply)
                                    },
                                    onSendSticker = { stk, reply ->
                                        viewModel.sendStickerMessage(chat.chatId, stk, reply)
                                    },
                                    onToggleFavoriteSticker = viewModel::toggleFavoriteSticker,
                                    onSendLocation = { lat, lon, label, mins, reply ->
                                        viewModel.sendLocationMessage(chat.chatId, lat, lon, label, mins, reply)
                                    },
                                    onSendPoll = { q, opts, multi, reply ->
                                        viewModel.sendPollMessage(chat.chatId, q, opts, multi, reply)
                                    },
                                    onVotePoll = viewModel::votePoll,
                                    onToggleReaction = viewModel::toggleReaction,
                                    onToggleStar = viewModel::toggleStarMessage,
                                    onTogglePinMessage = viewModel::togglePinMessage,
                                    onForwardMessage = viewModel::forwardMessage,
                                    onUpdateChatPrefs = { pin, mute, disp, wall ->
                                        viewModel.updateChatPreferences(chat.chatId, pin, mute, disp, wall)
                                    },
                                    onLockChat = { pin ->
                                        viewModel.lockChatWithPassword(chat.chatId, pin)
                                    },
                                    onUnlockChat = { pin ->
                                        viewModel.unlockChatWithPassword(chat.chatId, pin)
                                    },
                                    onScheduleMessage = { txt, delaySecs ->
                                        viewModel.scheduleMessage(chat.chatId, txt, delaySecs)
                                    },
                                    onCancelScheduled = viewModel::cancelScheduledMessage,
                                    onSaveQuickReply = viewModel::saveQuickReply,
                                    onDeleteQuickReply = viewModel::deleteQuickReply,
                                    onClearChat = { viewModel.clearChatHistory(chat.chatId) },
                                    onEditMessage = viewModel::editMessage,
                                    onDeleteForEveryone = viewModel::deleteMessageForEveryone,
                                    onDeleteForMe = viewModel::deleteMessageForMe,
                                    onToggleAudio = viewModel.audioPlayback::togglePlayPause,
                                    onSeekAudio = viewModel.audioPlayback::seekTo,
                                    onRewindOrForwardAudio = viewModel.audioPlayback::rewindOrForward,
                                    onCycleAudioSpeed = viewModel.audioPlayback::cycleSpeed,
                                    onCreateImageSticker = viewModel::createImageSticker,
                                    onCreateVideoSticker = viewModel::createVideoSticker,
                                    onShowMessage = viewModel::emitMessage
                                )
                            }
                        }

                        composable(
                            route = ZapRoutes.GROUP_INFO,
                            arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                        ) {
                            val group = selectedChat
                            if (group != null) {
                                GroupManagementScreen(
                                    group = group,
                                    myPhone = currentAccount.phoneNumber,
                                    knownContacts = knownContactAccounts,
                                    resolveName = viewModel::resolveName,
                                    resolveAvatar = viewModel::resolveAvatar,
                                    onBack = { navController.popBackStack() },
                                    onUpdateSettings = { t, r, sendAdmins, editAdmins, av ->
                                        viewModel.updateGroupSettings(group.chatId, t, r, sendAdmins, editAdmins, av)
                                    },
                                    onToggleAdmin = { target, make ->
                                        viewModel.toggleGroupAdmin(group.chatId, target, make)
                                    },
                                    onAddMember = { target, onOk, onErr ->
                                        viewModel.addGroupMember(group.chatId, target, onOk, onErr)
                                    },
                                    onRemoveMember = { target ->
                                        viewModel.removeGroupMember(group.chatId, target)
                                    },
                                    onLeaveGroup = {
                                        viewModel.leaveGroup(group.chatId) {
                                            viewModel.closeChat()
                                            navController.popBackStack(ZapRoutes.MAIN_TABS, false)
                                        }
                                    }
                                )
                            }
                        }

                        composable(ZapRoutes.SETTINGS) {
                            SettingsProfileScreen(
                                activeAccount = currentAccount,
                                allAccounts = allAccounts,
                                blockedContacts = contacts.filter { it.isBlocked },
                                starredMessages = starredMessages,
                                isDarkTheme = isDark,
                                appLanguage = appLanguage,
                                needsNotificationPermission = !hasNotifPerm,
                                needsOverlayPermission = !hasOverlayPerm,
                                resolveName = viewModel::resolveName,
                                onBack = { navController.popBackStack() },
                                onUpdateProfile = viewModel::updateProfile,
                                onSetNumberPassword = viewModel::setNumberPassword,
                                onToggleDarkMode = viewModel::setDarkMode,
                                onChangeLanguage = viewModel::setAppLanguage,
                                onUnblockContact = { target -> viewModel.toggleBlockContact(target, false) },
                                onSwitchAccount = viewModel::switchAccount,
                                onCreateNewNumber = { navController.navigate(ZapRoutes.ONBOARDING_ADD) },
                                onRequestNotifications = ::requestNotifPermission,
                                onRequestOverlay = ::launchOverlaySettings
                            )
                        }
                    }

                    // Compact incoming call pill inside app (doesn't interrupt gaming/chatting!)
                    if (callState.phase == CallPhase.RINGING_INCOMING) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .safeDrawingPadding()
                        ) {
                            InAppIncomingCallBanner(callState = callState)
                        }
                    }

                    // Draggable In-App Floating Mini Call Window (shows both cameras/feeds!)
                    if (callState.isActiveOrRinging && callState.isInAppMinimized &&
                        callState.phase != CallPhase.RINGING_INCOMING && !inAppWidgetDismissedToBanner
                    ) {
                        InAppFloatingCallWidget(
                            callState = callState,
                            onExpand = { CallCoordinator.setInAppMinimized(false) },
                            onDismissToBannerOnly = { inAppWidgetDismissedToBanner = true }
                        )
                    }

                    // Full Call Screen
                    if ((callState.phase == CallPhase.RINGING_OUTGOING || callState.phase == CallPhase.CONNECTED) &&
                        !callState.isInAppMinimized
                    ) {
                        ActiveCallFullScreen(
                            callState = callState,
                            onRequestScreenShare = {
                                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                            },
                            onStopScreenShare = {
                                CallCoordinator.setScreenSharing(false)
                                viewModel.emitMessage("Compartilhamento de tela encerrado.")
                            },
                            onMinimize = {
                                CallCoordinator.setInAppMinimized(true)
                            }
                        )
                    }
                }
            }

            // Global snackbar overlay when not inside main tabs
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
            )
        }

        if (showOverlayPromptDialog && !hasOverlayPerm) {
            AlertDialog(
                onDismissRequest = { showOverlayPromptDialog = false },
                title = { Text("Permitir Sobreposição de Chamadas") },
                text = {
                    Text(
                        "Para que as chamadas de voz e vídeo apareçam automaticamente em uma janelinha quando você sair do ZapLivre, ative a permissão 'Sobrepor a outros apps'."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showOverlayPromptDialog = false
                            launchOverlaySettings()
                        }
                    ) {
                        Text("Ativar Agora")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayPromptDialog = false }) {
                        Text("Depois")
                    }
                }
            )
        }
    }
    }
}
