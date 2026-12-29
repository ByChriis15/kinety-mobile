package com.apps.kinety_mobile.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class UserSessionManager(private val dataStore: DataStore<Preferences>) {

    companion object {
        private val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val KEY_REMEMBER_ME = booleanPreferencesKey("remember_me")
        private val KEY_AUTH_MODE = stringPreferencesKey("auth_mode")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_AVATAR_URL = stringPreferencesKey("user_avatar_url")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        private val KEY_LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        private val KEY_ACTIVE_WORKSPACE_ID = stringPreferencesKey("active_workspace_id")
        private val KEY_CLERK_CLIENT_TOKEN = stringPreferencesKey("clerk_client_token")
        private val KEY_CLERK_SESSION_ID = stringPreferencesKey("clerk_session_id")
        private val KEY_API_TOKEN = stringPreferencesKey("api_token")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_NOTIFIED_IDS = stringSetPreferencesKey("notified_notification_ids")
        private val KEY_NOTIFIED_IDS_SEEDED = booleanPreferencesKey("notified_ids_seeded")
    }

    val backendUrl: String
        get() = AppConfig.apiUrl.trim().removeSuffix("/")

    val clerkPublishableKey: String
        get() = AppConfig.clerkPublishableKey.trim()

    val isServerConfigured: Boolean
        get() = backendUrl.isNotBlank()

    val isClerkConfigured: Boolean
        get() = backendUrl.isNotBlank() && clerkPublishableKey.isNotBlank()

    val isLoggedInFlow: Flow<Boolean> = dataStore.data
        .map { prefs -> prefs[KEY_IS_LOGGED_IN] ?: false }
        .distinctUntilChanged()

    val rememberMeFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_REMEMBER_ME] ?: true
    }

    val authModeFlow: Flow<AuthMode> = dataStore.data.map { prefs ->
        AuthMode.fromName(prefs[KEY_AUTH_MODE])
    }

    val userNameFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_USER_NAME] ?: "Usuario Kinety"
    }

    val userEmailFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_USER_EMAIL] ?: ""
    }

    val userAvatarUrlFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_USER_AVATAR_URL]?.takeIf { it.isNotBlank() }
    }

    val userIdFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_USER_ID] ?: ""
    }

    val themeModeFlow: Flow<AppThemeMode> = dataStore.data.map { prefs ->
        AppThemeMode.fromName(prefs[KEY_THEME_MODE])
    }

    /** Vibración al tocar: activada por defecto. */
    val hapticsEnabledFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HAPTICS_ENABLED] ?: true
    }

    val lastProjectIdFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_PROJECT_ID]
    }

    val activeWorkspaceIdFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_WORKSPACE_ID]
    }

    val clerkClientTokenFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_CLERK_CLIENT_TOKEN] ?: ""
    }

    val clerkSessionIdFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_CLERK_SESSION_ID] ?: ""
    }

    val apiTokenFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_API_TOKEN] ?: ""
    }

    val notificationsEnabledFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATIONS_ENABLED] ?: true
    }

    val notifiedIdsFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_NOTIFIED_IDS] ?: emptySet()
    }

    val notifiedIdsSeededFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_NOTIFIED_IDS_SEEDED] ?: false
    }

    suspend fun saveSession(
        userId: String,
        name: String,
        email: String,
        rememberMe: Boolean,
        authMode: AuthMode = AuthMode.LOCAL,
        avatarUrl: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_IS_LOGGED_IN] = true
            prefs[KEY_USER_ID] = userId
            prefs[KEY_USER_NAME] = name
            prefs[KEY_USER_EMAIL] = email
            if (!avatarUrl.isNullOrBlank()) {
                prefs[KEY_USER_AVATAR_URL] = avatarUrl
            } else {
                prefs.remove(KEY_USER_AVATAR_URL)
            }
            prefs[KEY_REMEMBER_ME] = rememberMe
            prefs[KEY_AUTH_MODE] = authMode.name
        }
    }

    suspend fun updateUserProfile(
        name: String,
        email: String,
        avatarUrl: String?
    ) {
        dataStore.edit { prefs ->
            if (name.isNotBlank()) prefs[KEY_USER_NAME] = name
            if (email.isNotBlank()) prefs[KEY_USER_EMAIL] = email
            if (!avatarUrl.isNullOrBlank()) {
                prefs[KEY_USER_AVATAR_URL] = avatarUrl
            } else {
                prefs.remove(KEY_USER_AVATAR_URL)
            }
        }
    }

    suspend fun saveClerkSession(
        sessionId: String,
        clientToken: String
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_CLERK_SESSION_ID] = sessionId
            prefs[KEY_CLERK_CLIENT_TOKEN] = clientToken
        }
    }

    suspend fun savePatToken(token: String) {
        dataStore.edit { prefs ->
            prefs[KEY_API_TOKEN] = token.trim()
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setLastProjectId(projectId: String?) {
        dataStore.edit { prefs ->
            if (projectId != null) {
                prefs[KEY_LAST_PROJECT_ID] = projectId
            } else {
                prefs.remove(KEY_LAST_PROJECT_ID)
            }
        }
    }

    suspend fun setActiveWorkspaceId(workspaceId: String?) {
        dataStore.edit { prefs ->
            if (workspaceId != null) {
                prefs[KEY_ACTIVE_WORKSPACE_ID] = workspaceId
            } else {
                prefs.remove(KEY_ACTIVE_WORKSPACE_ID)
            }
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun markNotifiedIds(ids: Collection<String>, markSeeded: Boolean = true) {
        if (ids.isEmpty() && !markSeeded) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_NOTIFIED_IDS] ?: emptySet()
            val merged = (current + ids).toList().takeLast(250).toSet()
            prefs[KEY_NOTIFIED_IDS] = merged
            if (markSeeded) {
                prefs[KEY_NOTIFIED_IDS_SEEDED] = true
            }
        }
    }

    suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs[KEY_IS_LOGGED_IN] = false
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_USER_EMAIL)
            prefs.remove(KEY_USER_AVATAR_URL)
            prefs.remove(KEY_CLERK_CLIENT_TOKEN)
            prefs.remove(KEY_CLERK_SESSION_ID)
            prefs.remove(KEY_API_TOKEN)
            prefs.remove(KEY_ACTIVE_WORKSPACE_ID)
            prefs.remove(KEY_NOTIFIED_IDS)
            prefs.remove(KEY_NOTIFIED_IDS_SEEDED)
            prefs[KEY_AUTH_MODE] = AuthMode.LOCAL.name
        }
    }
}
