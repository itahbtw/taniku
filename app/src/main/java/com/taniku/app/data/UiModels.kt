package com.taniku.app.data

enum class SyncPhase { IDLE, SYNCING, OK, ERROR, OFFLINE }

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

enum class ToastType { INFO, SUCCESS, ERROR }

data class ToastMessage(
    val id: Long,
    val text: String,
    val type: ToastType = ToastType.INFO,
    val undoable: Boolean = false,
)

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val apkUrl: String,
    val changes: List<String> = emptyList(),
)

data class SyncConflict(
    val message: String,
    val serverVersion: Int? = null,
)

data class BackupPreview(
    val exportedAt: Long,
    val accountEmail: String,
    val versionName: String,
    val lahan: Int,
    val musim: Int,
    val aktivitas: Int,
    val panen: Int,
)

class BackupException(message: String) : Exception(message)

data class UiState(
    val ready: Boolean = false,
    val revision: Int = 0,
    val auth: Auth? = null,
    val authSkipped: Boolean = false,
    val showWelcome: Boolean = false,
    val showOnboarding: Boolean = false,
    val authPrompt: String? = null,
    val pendingVerificationEmail: String? = null,
    val syncPhase: SyncPhase = SyncPhase.IDLE,
    val syncMessage: String = "Data tersimpan lokal",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.HIJAU,
    val largeText: Boolean = false,
    val highContrast: Boolean = false,
    val betaChannel: Boolean = false,
    val selectedMusimId: Long? = null,
    val online: Boolean = true,
    val busy: Boolean = false,
    val toast: ToastMessage? = null,
    val canUndo: Boolean = false,
    val update: UpdateInfo? = null,
    val syncConflict: SyncConflict? = null,
)
