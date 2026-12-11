package com.jhdev.github.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jhdev.github.ui.theme.DEFAULT_THEME_SEED_ARGB
import com.jhdev.github.ui.theme.ThemePreference
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "repopulse_prefs")

enum class AuthMode {
  NONE,
  TOKEN,
  PUBLIC_EXPLORER,
}

@JsonClass(generateAdapter = true)
data class SavedAccount(
  val accountKey: String,
  val authMode: AuthMode,
  val token: String = "",
  val userLogin: String,
  val userName: String = "",
  val userAvatarUrl: String = "",
  val userBio: String = "",
  val publicReposCount: Int = 0,
  val privateReposCount: Int = 0,
  val oauthScopes: String = "",
)

data class UserSessionPrefs(
  val authMode: AuthMode = AuthMode.NONE,
  val activeAccountKey: String = "",
  val token: String = "",
  val userLogin: String = "",
  val userName: String = "",
  val userAvatarUrl: String = "",
  val userBio: String = "",
  val publicReposCount: Int = 0,
  val privateReposCount: Int = 0,
  val oauthScopes: String = "",
  val savedAccounts: List<SavedAccount> = emptyList(),
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val useDynamicColor: Boolean = false,
  val themeSeedColorArgb: Int = DEFAULT_THEME_SEED_ARGB,
  val syncIntervalSeconds: Int = 30,
  val lastSyncTimestampMs: Long = 0L,
  val lastReposEtag: String = "",
  val rateLimitRemaining: Int = -1,
  val rateLimitTotal: Int = -1,
  val pinnedRepos: List<String> = emptyList(),
  val directDeleteEnabled: Boolean = false,
  val directHomeOnLaunch: Boolean = true,
)

class AppPreferences(private val context: Context) {

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val accountsAdapter = moshi.adapter<List<SavedAccount>>(
    Types.newParameterizedType(List::class.java, SavedAccount::class.java)
  )

  private object Keys {
    val AUTH_MODE = stringPreferencesKey("auth_mode")
    val ACTIVE_ACCOUNT_KEY = stringPreferencesKey("active_account_key")
    val AUTH_TOKEN = stringPreferencesKey("auth_token")
    val USER_LOGIN = stringPreferencesKey("user_login")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_AVATAR = stringPreferencesKey("user_avatar")
    val USER_BIO = stringPreferencesKey("user_bio")
    val PUBLIC_REPOS_COUNT = intPreferencesKey("public_repos_count")
    val PRIVATE_REPOS_COUNT = intPreferencesKey("private_repos_count")
    val OAUTH_SCOPES = stringPreferencesKey("oauth_scopes")
    val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
    val THEME_PREF = stringPreferencesKey("theme_pref")
    val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    val THEME_SEED_COLOR = intPreferencesKey("theme_seed_color")
    val SYNC_INTERVAL_SEC = intPreferencesKey("sync_interval_sec")
    val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
    val LAST_ETAG = stringPreferencesKey("last_etag")
    val RATE_LIMIT_REMAINING = intPreferencesKey("rate_limit_remaining")
    val RATE_LIMIT_TOTAL = intPreferencesKey("rate_limit_total")
    val PINNED_REPOS = stringPreferencesKey("pinned_repos")
    val DIRECT_DELETE_ENABLED = booleanPreferencesKey("direct_delete_enabled")
    val DIRECT_HOME_ON_LAUNCH = booleanPreferencesKey("direct_home_on_launch")
  }

  private val bootstrapPrefs = context.getSharedPreferences("repopulse_bootstrap", Context.MODE_PRIVATE)

  private fun parseAccounts(json: String?): List<SavedAccount> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching { accountsAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  fun readBootstrapSession(): UserSessionPrefs {
    val mode = runCatching {
      AuthMode.valueOf(bootstrapPrefs.getString("auth_mode", AuthMode.NONE.name) ?: AuthMode.NONE.name)
    }.getOrDefault(AuthMode.NONE)
    val theme = runCatching {
      ThemePreference.valueOf(bootstrapPrefs.getString("theme_pref", ThemePreference.SYSTEM.name) ?: ThemePreference.SYSTEM.name)
    }.getOrDefault(ThemePreference.SYSTEM)
    val pinnedRaw = bootstrapPrefs.getString("pinned_repos", "").orEmpty()
    val pinned = pinnedRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    return UserSessionPrefs(
      authMode = mode,
      activeAccountKey = bootstrapPrefs.getString("active_account_key", "").orEmpty(),
      token = bootstrapPrefs.getString("auth_token", "").orEmpty(),
      userLogin = bootstrapPrefs.getString("user_login", "").orEmpty(),
      userName = bootstrapPrefs.getString("user_name", "").orEmpty(),
      userAvatarUrl = bootstrapPrefs.getString("user_avatar", "").orEmpty(),
      userBio = bootstrapPrefs.getString("user_bio", "").orEmpty(),
      publicReposCount = bootstrapPrefs.getInt("public_repos_count", 0),
      privateReposCount = bootstrapPrefs.getInt("private_repos_count", 0),
      oauthScopes = bootstrapPrefs.getString("oauth_scopes", "").orEmpty(),
      themePreference = theme,
      useDynamicColor = bootstrapPrefs.getBoolean("use_dynamic_color", false),
      themeSeedColorArgb = bootstrapPrefs.getInt("theme_seed_color", DEFAULT_THEME_SEED_ARGB),
      syncIntervalSeconds = bootstrapPrefs.getInt("sync_interval_sec", 30),
      lastSyncTimestampMs = bootstrapPrefs.getLong("last_sync_ms", 0L),
      pinnedRepos = pinned,
      directDeleteEnabled = bootstrapPrefs.getBoolean("direct_delete_enabled", false),
      directHomeOnLaunch = bootstrapPrefs.getBoolean("direct_home_on_launch", true),
    )
  }

  private fun saveBootstrapSnapshot(session: UserSessionPrefs) {
    bootstrapPrefs.edit()
      .putString("auth_mode", session.authMode.name)
      .putString("active_account_key", session.activeAccountKey)
      .putString("auth_token", session.token)
      .putString("user_login", session.userLogin)
      .putString("user_name", session.userName)
      .putString("user_avatar", session.userAvatarUrl)
      .putString("user_bio", session.userBio)
      .putInt("public_repos_count", session.publicReposCount)
      .putInt("private_repos_count", session.privateReposCount)
      .putString("oauth_scopes", session.oauthScopes)
      .putString("theme_pref", session.themePreference.name)
      .putBoolean("use_dynamic_color", session.useDynamicColor)
      .putInt("theme_seed_color", session.themeSeedColorArgb)
      .putInt("sync_interval_sec", session.syncIntervalSeconds)
      .putLong("last_sync_ms", session.lastSyncTimestampMs)
      .putString("pinned_repos", session.pinnedRepos.take(4).joinToString("|"))
      .putBoolean("direct_delete_enabled", session.directDeleteEnabled)
      .putBoolean("direct_home_on_launch", session.directHomeOnLaunch)
      .apply()
  }

  val sessionFlow: Flow<UserSessionPrefs> = context.dataStore.data.map { prefs ->
    val mode = runCatching {
      AuthMode.valueOf(prefs[Keys.AUTH_MODE] ?: AuthMode.NONE.name)
    }.getOrDefault(AuthMode.NONE)

    val theme = runCatching {
      ThemePreference.valueOf(prefs[Keys.THEME_PREF] ?: ThemePreference.SYSTEM.name)
    }.getOrDefault(ThemePreference.SYSTEM)

    val pinnedRaw = prefs[Keys.PINNED_REPOS].orEmpty()
    val pinned = pinnedRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    val login = prefs[Keys.USER_LOGIN].orEmpty()
    val activeKey = prefs[Keys.ACTIVE_ACCOUNT_KEY].orEmpty().ifBlank {
      if (mode != AuthMode.NONE && login.isNotBlank()) "${mode.name}:$login" else ""
    }
    var savedAccounts = parseAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
    if (savedAccounts.isEmpty() && mode != AuthMode.NONE && login.isNotBlank()) {
      savedAccounts = listOf(
        SavedAccount(
          accountKey = activeKey,
          authMode = mode,
          token = prefs[Keys.AUTH_TOKEN].orEmpty(),
          userLogin = login,
          userName = prefs[Keys.USER_NAME].orEmpty(),
          userAvatarUrl = prefs[Keys.USER_AVATAR].orEmpty(),
          userBio = prefs[Keys.USER_BIO].orEmpty(),
          publicReposCount = prefs[Keys.PUBLIC_REPOS_COUNT] ?: 0,
          privateReposCount = prefs[Keys.PRIVATE_REPOS_COUNT] ?: 0,
          oauthScopes = prefs[Keys.OAUTH_SCOPES].orEmpty(),
        )
      )
    }

    UserSessionPrefs(
      authMode = mode,
      activeAccountKey = activeKey,
      token = prefs[Keys.AUTH_TOKEN].orEmpty(),
      userLogin = login,
      userName = prefs[Keys.USER_NAME].orEmpty(),
      userAvatarUrl = prefs[Keys.USER_AVATAR].orEmpty(),
      userBio = prefs[Keys.USER_BIO].orEmpty(),
      publicReposCount = prefs[Keys.PUBLIC_REPOS_COUNT] ?: 0,
      privateReposCount = prefs[Keys.PRIVATE_REPOS_COUNT] ?: 0,
      oauthScopes = prefs[Keys.OAUTH_SCOPES].orEmpty(),
      savedAccounts = savedAccounts,
      themePreference = theme,
      useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
      themeSeedColorArgb = prefs[Keys.THEME_SEED_COLOR] ?: DEFAULT_THEME_SEED_ARGB,
      syncIntervalSeconds = prefs[Keys.SYNC_INTERVAL_SEC] ?: 30,
      lastSyncTimestampMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
      lastReposEtag = prefs[Keys.LAST_ETAG].orEmpty(),
      rateLimitRemaining = prefs[Keys.RATE_LIMIT_REMAINING] ?: -1,
      rateLimitTotal = prefs[Keys.RATE_LIMIT_TOTAL] ?: -1,
      pinnedRepos = pinned,
      directDeleteEnabled = prefs[Keys.DIRECT_DELETE_ENABLED] ?: false,
      directHomeOnLaunch = prefs[Keys.DIRECT_HOME_ON_LAUNCH] ?: true,
    ).also { saveBootstrapSnapshot(it) }
  }

  suspend fun saveTokenSession(
    token: String,
    login: String,
    name: String,
    avatarUrl: String,
    bio: String,
    publicRepos: Int,
    privateRepos: Int,
    scopes: String,
  ) {
    val account = SavedAccount(
      accountKey = "${AuthMode.TOKEN.name}:${login.lowercase()}",
      authMode = AuthMode.TOKEN,
      token = token.trim(),
      userLogin = login,
      userName = name,
      userAvatarUrl = avatarUrl,
      userBio = bio,
      publicReposCount = publicRepos,
      privateReposCount = privateRepos,
      oauthScopes = scopes,
    )
    upsertAndActivateAccount(account)
  }

  suspend fun savePublicExplorerSession(
    login: String,
    name: String,
    avatarUrl: String,
    bio: String,
    publicRepos: Int,
  ) {
    val account = SavedAccount(
      accountKey = "${AuthMode.PUBLIC_EXPLORER.name}:${login.lowercase()}",
      authMode = AuthMode.PUBLIC_EXPLORER,
      token = "",
      userLogin = login,
      userName = name,
      userAvatarUrl = avatarUrl,
      userBio = bio,
      publicReposCount = publicRepos,
      privateReposCount = 0,
      oauthScopes = "public_read_only",
    )
    upsertAndActivateAccount(account)
  }

  private suspend fun upsertAndActivateAccount(account: SavedAccount) {
    context.dataStore.edit { prefs ->
      val current = parseAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
      val existingIdx = current.indexOfFirst { it.accountKey == account.accountKey }
      if (existingIdx >= 0) {
        current[existingIdx] = account
      } else {
        current.add(0, account)
      }
      prefs[Keys.SAVED_ACCOUNTS_JSON] = accountsAdapter.toJson(current)
      applyAccountToPrefs(prefs, account)
    }
  }

  suspend fun replaceAccountToken(targetAccountKey: String?, updated: SavedAccount) {
    context.dataStore.edit { prefs ->
      val current = parseAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
      val activeKey = prefs[Keys.ACTIVE_ACCOUNT_KEY].orEmpty()
      val targetKey = targetAccountKey?.ifBlank { null } ?: activeKey
      current.removeAll { it.accountKey == updated.accountKey && it.accountKey != targetKey }
      val targetIdx = current.indexOfFirst { it.accountKey == targetKey }
      if (targetIdx >= 0) {
        current[targetIdx] = updated
      } else {
        current.add(0, updated)
      }
      prefs[Keys.SAVED_ACCOUNTS_JSON] = accountsAdapter.toJson(current)
      if (activeKey == targetKey || activeKey.isBlank() || activeKey == updated.accountKey) {
        applyAccountToPrefs(prefs, updated)
      }
    }
  }

  suspend fun switchToAccount(accountKey: String): SavedAccount? {
    var switched: SavedAccount? = null
    context.dataStore.edit { prefs ->
      val list = parseAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
      val target = list.firstOrNull { it.accountKey == accountKey }
      if (target != null) {
        applyAccountToPrefs(prefs, target)
        switched = target
      }
    }
    return switched
  }

  suspend fun removeAccount(accountKey: String): SavedAccount? {
    var nextActive: SavedAccount? = null
    context.dataStore.edit { prefs ->
      val current = parseAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
      current.removeAll { it.accountKey == accountKey }
      prefs[Keys.SAVED_ACCOUNTS_JSON] = accountsAdapter.toJson(current)
      val currentActiveKey = prefs[Keys.ACTIVE_ACCOUNT_KEY].orEmpty()
      if (currentActiveKey == accountKey || current.isEmpty()) {
        val fallback = current.firstOrNull()
        if (fallback != null) {
          applyAccountToPrefs(prefs, fallback)
          nextActive = fallback
        } else {
          clearActiveFields(prefs)
        }
      } else {
        nextActive = current.firstOrNull { it.accountKey == currentActiveKey }
      }
    }
    return nextActive
  }

  private fun applyAccountToPrefs(prefs: androidx.datastore.preferences.core.MutablePreferences, account: SavedAccount) {
    prefs[Keys.AUTH_MODE] = account.authMode.name
    prefs[Keys.ACTIVE_ACCOUNT_KEY] = account.accountKey
    prefs[Keys.AUTH_TOKEN] = account.token
    prefs[Keys.USER_LOGIN] = account.userLogin
    prefs[Keys.USER_NAME] = account.userName
    prefs[Keys.USER_AVATAR] = account.userAvatarUrl
    prefs[Keys.USER_BIO] = account.userBio
    prefs[Keys.PUBLIC_REPOS_COUNT] = account.publicReposCount
    prefs[Keys.PRIVATE_REPOS_COUNT] = account.privateReposCount
    prefs[Keys.OAUTH_SCOPES] = account.oauthScopes
    prefs[Keys.LAST_ETAG] = ""
  }

  private fun clearActiveFields(prefs: androidx.datastore.preferences.core.MutablePreferences) {
    prefs[Keys.AUTH_MODE] = AuthMode.NONE.name
    prefs[Keys.ACTIVE_ACCOUNT_KEY] = ""
    prefs[Keys.AUTH_TOKEN] = ""
    prefs[Keys.USER_LOGIN] = ""
    prefs[Keys.USER_NAME] = ""
    prefs[Keys.USER_AVATAR] = ""
    prefs[Keys.USER_BIO] = ""
    prefs[Keys.PUBLIC_REPOS_COUNT] = 0
    prefs[Keys.PRIVATE_REPOS_COUNT] = 0
    prefs[Keys.OAUTH_SCOPES] = ""
    prefs[Keys.LAST_SYNC_MS] = 0L
    prefs[Keys.LAST_ETAG] = ""
    prefs[Keys.PINNED_REPOS] = ""
  }

  suspend fun clearSession() {
    context.dataStore.edit { prefs ->
      prefs[Keys.SAVED_ACCOUNTS_JSON] = "[]"
      clearActiveFields(prefs)
    }
  }

  suspend fun updateSyncMetadata(
    timestampMs: Long,
    etag: String?,
    rateRemaining: Int?,
    rateTotal: Int?,
    scopes: String? = null,
  ) {
    context.dataStore.edit { prefs ->
      prefs[Keys.LAST_SYNC_MS] = timestampMs
      if (etag != null) prefs[Keys.LAST_ETAG] = etag
      if (rateRemaining != null) prefs[Keys.RATE_LIMIT_REMAINING] = rateRemaining
      if (rateTotal != null) prefs[Keys.RATE_LIMIT_TOTAL] = rateTotal
      if (!scopes.isNullOrBlank()) prefs[Keys.OAUTH_SCOPES] = scopes
    }
  }

  suspend fun clearSyncEtag() {
    context.dataStore.edit { prefs ->
      prefs[Keys.LAST_ETAG] = ""
      prefs[Keys.LAST_SYNC_MS] = 0L
    }
  }

  suspend fun setThemePreference(theme: ThemePreference) {
    context.dataStore.edit { it[Keys.THEME_PREF] = theme.name }
  }

  suspend fun setUseDynamicColor(enabled: Boolean) {
    context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
  }

  suspend fun setThemeSeedColor(argb: Int) {
    context.dataStore.edit {
      it[Keys.THEME_SEED_COLOR] = argb
      it[Keys.USE_DYNAMIC_COLOR] = false
    }
  }

  suspend fun setSyncIntervalSeconds(seconds: Int) {
    context.dataStore.edit { it[Keys.SYNC_INTERVAL_SEC] = seconds }
  }

  suspend fun setPinnedRepos(fullNames: List<String>) {
    context.dataStore.edit { prefs ->
      prefs[Keys.PINNED_REPOS] = fullNames.distinct().take(4).joinToString("|")
    }
  }

  suspend fun setDirectDeleteEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DIRECT_DELETE_ENABLED] = enabled }
  }

  suspend fun setDirectHomeOnLaunch(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DIRECT_HOME_ON_LAUNCH] = enabled }
  }
}
