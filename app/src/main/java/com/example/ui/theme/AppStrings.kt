package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

data class ZapStrings(
    val languageCode: String,
    val chatsTab: String,
    val storiesTab: String,
    val callsTab: String,
    val settingsTitle: String,
    val searchChatsPlaceholder: String,
    val allFilter: String,
    val lockedFilter: String,
    val newChat: String,
    val broadcastList: String,
    val createGroup: String,
    val switchNumber: String,
    val typeMessageHint: String,
    val send: String,
    val saveProfile: String,
    val darkTheme: String,
    val offlineMode: String,
    val appLanguageLabel: String,
    val systemLanguageOption: String,
    val blockedContactsTitle: String,
    val unblock: String,
    val blockContact: String,
    val blockAndDeleteChat: String,
    val blockedYouBanner: String,
    val blockedByPeerBanner: String,
    val starredMessagesTitle: String,
    val stickersTitle: String,
    val stickersAllTab: String,
    val stickersFavoritesTab: String,
    val addToFavorites: String,
    val removeFromFavorites: String,
    val back: String,
    val close: String
)

private val PtStrings = ZapStrings(
    languageCode = "pt",
    chatsTab = "Conversas",
    storiesTab = "Stories",
    callsTab = "Chamadas",
    settingsTitle = "Perfil e Configurações",
    searchChatsPlaceholder = "Buscar conversas, grupos ou bloqueados...",
    allFilter = "Todas",
    lockedFilter = "Trancadas",
    newChat = "Nova conversa",
    broadcastList = "Lista de transmissão",
    createGroup = "Criar grupo",
    switchNumber = "Alternar número",
    typeMessageHint = "Mensagem ou @menção...",
    send = "Enviar",
    saveProfile = "Salvar Perfil",
    darkTheme = "Tema Escuro",
    offlineMode = "Simular Modo Offline (1 risquinho)",
    appLanguageLabel = "Idioma do aplicativo",
    systemLanguageOption = "Idioma do celular (Automático)",
    blockedContactsTitle = "Contatos Bloqueados",
    unblock = "Desbloquear",
    blockContact = "Bloquear contato",
    blockAndDeleteChat = "Bloquear e apagar conversa",
    blockedYouBanner = "Você bloqueou este contato. Só você pode desbloquear.",
    blockedByPeerBanner = "Você não pode enviar mensagens para este contato.",
    starredMessagesTitle = "Mensagens Favoritas",
    stickersTitle = "Figurinhas",
    stickersAllTab = "Todas",
    stickersFavoritesTab = "Favoritas",
    addToFavorites = "Adicionar às Favoritas",
    removeFromFavorites = "Remover das Favoritas",
    back = "Voltar",
    close = "Fechar"
)

private val EnStrings = ZapStrings(
    languageCode = "en",
    chatsTab = "Chats",
    storiesTab = "Stories",
    callsTab = "Calls",
    settingsTitle = "Profile & Settings",
    searchChatsPlaceholder = "Search chats, groups, or blocked...",
    allFilter = "All",
    lockedFilter = "Locked",
    newChat = "New chat",
    broadcastList = "Broadcast list",
    createGroup = "Create group",
    switchNumber = "Switch number",
    typeMessageHint = "Message or @mention...",
    send = "Send",
    saveProfile = "Save Profile",
    darkTheme = "Dark Theme",
    offlineMode = "Simulate Offline Mode (1 tick)",
    appLanguageLabel = "App language",
    systemLanguageOption = "Device language (Automatic)",
    blockedContactsTitle = "Blocked Contacts",
    unblock = "Unblock",
    blockContact = "Block contact",
    blockAndDeleteChat = "Block & delete chat",
    blockedYouBanner = "You blocked this contact. Only you can unblock.",
    blockedByPeerBanner = "You cannot send messages to this contact.",
    starredMessagesTitle = "Starred Messages",
    stickersTitle = "Stickers",
    stickersAllTab = "All",
    stickersFavoritesTab = "Favorites",
    addToFavorites = "Add to Favorites",
    removeFromFavorites = "Remove from Favorites",
    back = "Back",
    close = "Close"
)

private val EsStrings = ZapStrings(
    languageCode = "es",
    chatsTab = "Chats",
    storiesTab = "Estados",
    callsTab = "Llamadas",
    settingsTitle = "Perfil y Ajustes",
    searchChatsPlaceholder = "Buscar chats, grupos o bloqueados...",
    allFilter = "Todas",
    lockedFilter = "Bloqueados",
    newChat = "Nuevo chat",
    broadcastList = "Lista de difusión",
    createGroup = "Crear grupo",
    switchNumber = "Cambiar número",
    typeMessageHint = "Mensaje o @mención...",
    send = "Enviar",
    saveProfile = "Guardar Perfil",
    darkTheme = "Tema Oscuro",
    offlineMode = "Simular Modo Sin Conexión (1 tic)",
    appLanguageLabel = "Idioma de la aplicación",
    systemLanguageOption = "Idioma del teléfono (Automático)",
    blockedContactsTitle = "Contactos Bloqueados",
    unblock = "Desbloquear",
    blockContact = "Bloquear contacto",
    blockAndDeleteChat = "Bloquear y borrar chat",
    blockedYouBanner = "Bloqueaste este contacto. Solo tú puedes desbloquear.",
    blockedByPeerBanner = "No puedes enviar mensajes a este contacto.",
    starredMessagesTitle = "Mensajes Destacados",
    stickersTitle = "Stickers",
    stickersAllTab = "Todos",
    stickersFavoritesTab = "Favoritos",
    addToFavorites = "Añadir a Favoritos",
    removeFromFavorites = "Quitar de Favoritos",
    back = "Volver",
    close = "Cerrar"
)

fun resolveStrings(languageSetting: String): ZapStrings {
    val resolvedCode = if (languageSetting == "system") {
        Locale.getDefault().language.lowercase()
    } else {
        languageSetting.lowercase()
    }
    return when {
        resolvedCode.startsWith("en") -> EnStrings
        resolvedCode.startsWith("es") -> EsStrings
        else -> PtStrings
    }
}

val LocalZapStrings = staticCompositionLocalOf { PtStrings }
val LocalAppTimeZone = staticCompositionLocalOf { "America/Sao_Paulo" }
