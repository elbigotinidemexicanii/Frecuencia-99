package com.example.game.model

enum class AppScreen {
    INTRO,
    MENU,
    PLAYING
}

enum class GameLanguage(val code: String, val displayName: String) {
    ES("es", "Español"),
    EN("en", "English"),
    PT("pt", "Português");

    companion object {
        fun fromCode(code: String): GameLanguage =
            entries.firstOrNull { it.code == code } ?: ES
    }
}

enum class GraphicsQuality(val labelKey: String, val renderScale: Float, val fogDensity: Float, val dustEnabled: Boolean) {
    LOW("quality_low", 0.65f, 0.095f, false),
    MEDIUM("quality_medium", 0.85f, 0.075f, true),
    HIGH("quality_high", 1.0f, 0.06f, true);

    companion object {
        fun fromOrdinalSafe(value: Int): GraphicsQuality =
            entries.getOrElse(value) { MEDIUM }
    }
}

enum class GamePhase {
    BOOTH_IDLE,
    RADIO_TUNING,
    CALLER_STAGE_1,
    CALLER_STAGE_2,
    CALLER_STAGE_3,
    CALLER_STAGE_4,
    INTRUDERS_INCOMING,
    HIDE_UNDER_DESK,
    REPAIR_WINDOWS,
    SURVIVAL_WATCH,
    ENDING_SAFE,
    ENDING_CAUGHT,
    ENDING_SLEEP
}

enum class InteractableType {
    RADIO,
    TABLET,
    HIDE_SPOT,
    WALL_MAP,
    FAMILY_PHOTO,
    OLD_PHONE,
    FRONT_DOOR,
    FLASHLIGHT,
    FOOD,
    WATER,
    HAMMER,
    PLANKS,
    WINDOW_1,
    WINDOW_2,
    WINDOW_3,
    OLD_PC
}

enum class HeldItem {
    NONE,
    MICROPHONE,
    FLASHLIGHT,
    HAMMER,
    WOOD_PLANK,
    FOOD,
    WATER
}

enum class CameraFeedId(val code: String) {
    CAM_01_EXTERIOR("CAM 01"),
    CAM_02_LIVING("CAM 02"),
    CAM_03_KITCHEN("CAM 03"),
    CAM_04_STAIRS("CAM 04")
}

data class RadioChoice(
    val id: String,
    val label: String,
    val nextStage: Int,
    val correct: Boolean
)

data class SubtitleMessage(
    val speaker: String,
    val text: String,
    val isAlert: Boolean = false,
    val isCaller: Boolean = false,
    val isHost: Boolean = false,
    val id: Long = System.nanoTime()
)

data class GameSettings(
    val language: GameLanguage = GameLanguage.ES,
    val quality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val musicMuted: Boolean = false,
    val inverseHeadphoneAudio: Boolean = true,
    val micStealthEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val showTouchControls: Boolean = true
)

data class WorldRenderState(
    val playerX: Float = 0.0f,
    val playerY: Float = 1.25f, // Seated at booth initially
    val playerZ: Float = -1.1f,
    val yaw: Float = 0.0f,      // Looking North (-Z) toward desk
    val pitch: Float = -0.10f,
    val isSeated: Boolean = true,
    val isCrouching: Boolean = false,
    val isHiding: Boolean = false,
    val isSprinting: Boolean = false,
    val moveBobPhase: Float = 0f,
    val moveAmount: Float = 0f,
    val heldItem: HeldItem = HeldItem.NONE,
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val flashlightBattery: Float = 1.0f,
    val hasHammer: Boolean = false,
    val plankCount: Int = 0,
    val windowsBroken: BooleanArray = BooleanArray(3) { false },
    val windowsBoarded: BooleanArray = BooleanArray(3) { false },
    val dayProgress: Float = 0.96f, // 0..1 where 0.0=midnight, 0.25=dawn, 0.5=noon, 0.75=dusk
    val quality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val intruderActive: Boolean = false,
    val intruderPosX: Float = -3.8f,
    val intruderPosY: Float = 2.7f,
    val intruderPosZ: Float = -5.2f,
    val flickerIntensity: Float = 1.0f,
    val handActionPulse: Float = 0f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorldRenderState) return false
        return playerX == other.playerX &&
            playerY == other.playerY &&
            playerZ == other.playerZ &&
            yaw == other.yaw &&
            pitch == other.pitch &&
            isSeated == other.isSeated &&
            isCrouching == other.isCrouching &&
            isHiding == other.isHiding &&
            isSprinting == other.isSprinting &&
            heldItem == other.heldItem &&
            hasFlashlight == other.hasFlashlight &&
            flashlightOn == other.flashlightOn &&
            hasHammer == other.hasHammer &&
            plankCount == other.plankCount &&
            windowsBroken.contentEquals(other.windowsBroken) &&
            windowsBoarded.contentEquals(other.windowsBoarded) &&
            dayProgress == other.dayProgress &&
            quality == other.quality &&
            intruderActive == other.intruderActive
    }

    override fun hashCode(): Int {
        var result = playerX.hashCode()
        result = 31 * result + yaw.hashCode()
        result = 31 * result + pitch.hashCode()
        result = 31 * result + isHiding.hashCode()
        result = 31 * result + windowsBroken.contentHashCode()
        result = 31 * result + windowsBoarded.contentHashCode()
        return result
    }
}

data class GameUiState(
    val screen: AppScreen = AppScreen.INTRO,
    val phase: GamePhase = GamePhase.BOOTH_IDLE,
    val hasLocalSave: Boolean = false,
    val isPaused: Boolean = false,
    val showSettings: Boolean = false,
    val showControlsInfo: Boolean = false,
    val showRadioConsole: Boolean = false,
    val showTablet: Boolean = false,
    val showPhotoInspect: Boolean = false,
    val showMapInspect: Boolean = false,
    val activeCamera: CameraFeedId = CameraFeedId.CAM_01_EXTERIOR,
    val tunedFrequency: Float = 88.4f,
    val signalLocked: Boolean = false,
    val callerMistakes: Int = 0,
    val radioChoices: List<RadioChoice> = emptyList(),
    val callerLine: String = "",
    val activePrompt: InteractableType? = null,
    val subtitle: SubtitleMessage? = null,
    // Survival stats (0..100)
    val stamina: Float = 100f,
    val hunger: Float = 82f,
    val thirst: Float = 78f,
    val awakeEnergy: Float = 90f,
    val isExhausted: Boolean = false,
    // Inventory & progress
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val hasHammer: Boolean = false,
    val plankCount: Int = 0,
    val foodCount: Int = 3,
    val waterCount: Int = 3,
    val windowsBroken: List<Boolean> = listOf(false, false, false),
    val windowsBoarded: List<Boolean> = listOf(false, false, false),
    val isSeated: Boolean = true,
    val isCrouching: Boolean = false,
    val isHiding: Boolean = false,
    val isSprinting: Boolean = false,
    // Siege & microphone stealth
    val siegeRound: Int = 0,
    val siegeTotalRounds: Int = 3,
    val siegeRoundProgress: Float = 0f,
    val micLevel: Float = 0f,
    val dangerMeter: Float = 0f,
    val micPermissionGranted: Boolean = false,
    val holdingBreathFallback: Boolean = false,
    val intruderLocation: CameraFeedId = CameraFeedId.CAM_01_EXTERIOR,
    val intruderAlertActive: Boolean = false,
    val isHoldingQuiet: Boolean = false,
    // Time & date
    val gameMinutesElapsed: Float = 23f * 60f + 15f, // Starts Oct 14, 2026 23:15
    val formattedDateTime: String = "14 OCT 2026 · 23:15",
    val isNight: Boolean = true,
    // Current settings
    val settings: GameSettings = GameSettings(),
    // Current location label
    val currentZoneKey: String = "zone_basement",
    // Toast-style subtle feedback
    val saveFlash: Boolean = false,
    // End stats
    val endingReasonKey: String = "",
    val windowsFixedCount: Int = 0,
    val callerSaved: Boolean = false
)
