package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.GameSaveEntity
import com.example.game.audio.MicMonitor
import com.example.game.audio.SoundEngine
import com.example.game.audio.VoiceEngine
import com.example.game.model.AppScreen
import com.example.game.model.CameraFeedId
import com.example.game.model.GameLanguage
import com.example.game.model.GamePhase
import com.example.game.model.GameSettings
import com.example.game.model.GameUiState
import com.example.game.model.GraphicsQuality
import com.example.game.model.HeldItem
import com.example.game.model.InteractableType
import com.example.game.model.Localization
import com.example.game.model.RadioChoice
import com.example.game.model.SubtitleMessage
import com.example.game.model.WorldRenderState
import com.example.game.world.HouseMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GameRepository(GameDatabase.getInstance(application).gameSaveDao())
    val soundEngine = SoundEngine(viewModelScope)
    private val voiceEngine = VoiceEngine(application)
    private val micMonitor = MicMonitor(application, viewModelScope) { level ->
        currentMicLevel = level
    }

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // Direct lock-free reference read by OpenGL renderer thread every frame
    var renderStateRef: AtomicReference<WorldRenderState>? = null

    private var simJob: Job? = null
    private var autoSaveAccum = 0f
    private var uiSyncAccum = 0f
    private var heartbeatAccum = 0f
    private var stepAccum = 0f
    private var flickerPhase = 0f
    private var handActionPulse = 0f
    private var subtitleClearTimer = 0f

    // Player physical state
    private var playerX = 0.0f
    private var floorY = HouseMap.BASEMENT_Y
    private var playerZ = -1.1f
    private var yaw = 0.0f
    private var pitch = -0.10f
    private var bobPhase = 0f
    private var moveAmount = 0f
    private var moveInputX = 0f
    private var moveInputY = 0f
    private var sprintInput = false
    private var currentMicLevel = 0f
    private var intruderTimer = 0f
    private var incomingTimer = 0f
    private var siegeKnockTimer = 0f
    private var dangerMeter = 0f
    private var sleepyWarnCooldown = 0f

    // Pre-allocated mutable arrays for fast render sync
    private val windowsBrokenArr = BooleanArray(3) { false }
    private val windowsBoardedArr = BooleanArray(3) { false }

    init {
        loadSavedSettingsAndCheckSave()
        soundEngine.startAmbient()
        startSimulationLoop()
    }

    private fun loadSavedSettingsAndCheckSave() {
        viewModelScope.launch {
            val saved = repository.loadSave()
            if (saved != null) {
                val settings = GameSettings(
                    language = GameLanguage.fromCode(saved.languageCode),
                    quality = GraphicsQuality.fromOrdinalSafe(saved.qualityOrdinal),
                    musicMuted = saved.musicMuted,
                    inverseHeadphoneAudio = saved.inverseHeadphoneAudio,
                    micStealthEnabled = saved.micStealthEnabled,
                    lookSensitivity = saved.lookSensitivity,
                    showTouchControls = saved.showTouchControls
                )
                soundEngine.musicMuted = settings.musicMuted
                soundEngine.inverseHeadphoneAudio = settings.inverseHeadphoneAudio
                _uiState.update {
                    it.copy(
                        hasLocalSave = saved.hasActiveGame,
                        settings = settings,
                        micPermissionGranted = micMonitor.hasPermission()
                    )
                }
            } else {
                _uiState.update { it.copy(micPermissionGranted = micMonitor.hasPermission()) }
            }
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(micPermissionGranted = granted) }
        if (granted && _uiState.value.isHiding && _uiState.value.settings.micStealthEnabled) {
            micMonitor.start()
        }
    }

    fun finishIntro() {
        soundEngine.playClick()
        _uiState.update { it.copy(screen = AppScreen.MENU) }
    }

    fun startNewGame() {
        soundEngine.playClick()
        playerX = 0.0f
        floorY = HouseMap.BASEMENT_Y
        playerZ = -1.1f
        yaw = 0.0f
        pitch = -0.10f
        bobPhase = 0f
        dangerMeter = 0f
        incomingTimer = 0f
        siegeKnockTimer = 0f
        sleepyWarnCooldown = 0f
        for (i in 0 until 3) {
            windowsBrokenArr[i] = false
            windowsBoardedArr[i] = false
        }
        micMonitor.stop()
        soundEngine.radioStaticLevel = 0.08f
        soundEngine.tensionLevel = 0.12f

        val lang = _uiState.value.settings.language
        val startMins = 23f * 60f + 15f
        _uiState.update {
            GameUiState(
                screen = AppScreen.PLAYING,
                phase = GamePhase.BOOTH_IDLE,
                hasLocalSave = true,
                stamina = 100f,
                hunger = 84f,
                thirst = 80f,
                awakeEnergy = 92f,
                isSeated = true,
                tunedFrequency = 88.4f,
                gameMinutesElapsed = startMins,
                formattedDateTime = Localization.formatGameDateTime(startMins, lang),
                settings = it.settings,
                micPermissionGranted = micMonitor.hasPermission()
            )
        }
        showSubtitle("speaker_host", "msg_host_ready", isHost = true, speak = true)
        saveProgressLocal()
    }

    fun continueLocalSave() {
        viewModelScope.launch {
            val s = repository.loadSave() ?: run {
                startNewGame()
                return@launch
            }
            soundEngine.playClick()
            playerX = s.playerX
            floorY = if (s.playerY > 1.8f) HouseMap.UPPER_Y else HouseMap.BASEMENT_Y
            playerZ = s.playerZ
            yaw = s.yaw
            pitch = -0.05f
            for (i in 0 until 3) {
                windowsBrokenArr[i] = (s.windowsBrokenMask and (1 shl i)) != 0
                windowsBoardedArr[i] = (s.windowsBoardedMask and (1 shl i)) != 0
            }
            val phase = runCatching { GamePhase.valueOf(s.phaseName) }.getOrDefault(GamePhase.BOOTH_IDLE)
            val lang = GameLanguage.fromCode(s.languageCode)
            _uiState.update {
                it.copy(
                    screen = AppScreen.PLAYING,
                    phase = phase,
                    hasLocalSave = true,
                    isPaused = false,
                    isSeated = s.isSeated,
                    isHiding = false,
                    tunedFrequency = s.tunedFrequency,
                    signalLocked = s.signalLocked,
                    callerMistakes = s.callerMistakes,
                    callerSaved = s.callerSaved,
                    stamina = s.stamina,
                    hunger = s.hunger,
                    thirst = s.thirst,
                    awakeEnergy = s.awakeEnergy,
                    hasFlashlight = s.hasFlashlight,
                    flashlightOn = s.flashlightOn,
                    hasHammer = s.hasHammer,
                    plankCount = s.plankCount,
                    foodCount = s.foodCount,
                    waterCount = s.waterCount,
                    windowsBroken = windowsBrokenArr.toList(),
                    windowsBoarded = windowsBoardedArr.toList(),
                    gameMinutesElapsed = s.gameMinutesElapsed,
                    formattedDateTime = Localization.formatGameDateTime(s.gameMinutesElapsed, lang),
                    siegeRound = s.siegeRound,
                    micPermissionGranted = micMonitor.hasPermission()
                )
            }
        }
    }

    fun returnToMainMenu() {
        saveProgressLocal()
        micMonitor.stop()
        voiceEngine.stop()
        soundEngine.radioStaticLevel = 0f
        soundEngine.tensionLevel = 0.08f
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                isPaused = false,
                showRadioConsole = false,
                showTablet = false,
                showPhotoInspect = false,
                showMapInspect = false,
                showSettings = false,
                showControlsInfo = false
            )
        }
    }

    fun togglePause() {
        if (_uiState.value.screen != AppScreen.PLAYING) return
        val phase = _uiState.value.phase
        if (phase == GamePhase.ENDING_SAFE || phase == GamePhase.ENDING_CAUGHT || phase == GamePhase.ENDING_SLEEP) return
        soundEngine.playClick()
        _uiState.update {
            it.copy(
                isPaused = !it.isPaused,
                showSettings = false,
                showControlsInfo = false
            )
        }
    }

    fun openSettings(open: Boolean) {
        soundEngine.playClick()
        _uiState.update { it.copy(showSettings = open, showControlsInfo = false) }
    }

    fun openControlsInfo(open: Boolean) {
        soundEngine.playClick()
        _uiState.update { it.copy(showControlsInfo = open, showSettings = false) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        _uiState.update { state ->
            val next = transform(state.settings)
            soundEngine.musicMuted = next.musicMuted
            soundEngine.inverseHeadphoneAudio = next.inverseHeadphoneAudio
            state.copy(
                settings = next,
                formattedDateTime = Localization.formatGameDateTime(state.gameMinutesElapsed, next.language)
            )
        }
        if (_uiState.value.settings.musicMuted) {
            voiceEngine.stop()
        }
        if (!_uiState.value.settings.micStealthEnabled) {
            micMonitor.stop()
        } else if (_uiState.value.isHiding) {
            micMonitor.start()
        }
        saveProgressLocal(showBadge = false)
    }

    fun toggleMusicMute() {
        updateSettings { it.copy(musicMuted = !it.musicMuted) }
    }

    fun toggleTablet() {
        if (_uiState.value.screen != AppScreen.PLAYING || _uiState.value.isPaused) return
        soundEngine.playClick()
        _uiState.update {
            it.copy(
                showTablet = !it.showTablet,
                showRadioConsole = false,
                showPhotoInspect = false,
                showMapInspect = false
            )
        }
    }

    fun selectCamera(feed: CameraFeedId) {
        soundEngine.playClick()
        _uiState.update { it.copy(activeCamera = feed) }
    }

    fun closeOverlays() {
        soundEngine.playClick()
        soundEngine.radioStaticLevel = if (_uiState.value.phase == GamePhase.BOOTH_IDLE) 0.06f else 0.0f
        _uiState.update {
            it.copy(
                showRadioConsole = false,
                showTablet = false,
                showPhotoInspect = false,
                showMapInspect = false
            )
        }
    }

    fun toggleFlashlight() {
        val state = _uiState.value
        if (state.screen != AppScreen.PLAYING || !state.hasFlashlight || state.isHiding) return
        soundEngine.playClick()
        _uiState.update { it.copy(flashlightOn = !it.flashlightOn) }
    }

    fun setMoveInput(x: Float, y: Float) {
        moveInputX = x.coerceIn(-1f, 1f)
        moveInputY = y.coerceIn(-1f, 1f)
        // Standing up smoothly from booth chair if player starts walking
        if (_uiState.value.isSeated && (abs(x) > 0.25f || abs(y) > 0.25f)) {
            _uiState.update { it.copy(isSeated = false) }
            showSubtitle("speaker_system", "msg_seated")
        }
    }

    fun addLookDelta(dx: Float, dy: Float) {
        if (_uiState.value.isPaused || _uiState.value.showRadioConsole || _uiState.value.showTablet) return
        val sens = 0.0042f * _uiState.value.settings.lookSensitivity
        yaw += dx * sens
        pitch = (pitch - dy * sens).coerceIn(-0.95f, 0.95f)
    }

    fun setSprintInput(active: Boolean) {
        sprintInput = active
    }

    fun setHoldBreath(holding: Boolean) {
        _uiState.update { it.copy(holdingBreathFallback = holding) }
    }

    fun toggleCrouchOrHide() {
        val state = _uiState.value
        if (state.screen != AppScreen.PLAYING || state.isPaused) return
        soundEngine.playClick()
        if (state.isHiding) {
            // Crawl out from under desk
            playerZ = -1.25f
            micMonitor.stop()
            _uiState.update { it.copy(isHiding = false, isCrouching = true, holdingBreathFallback = false) }
        } else if (HouseMap.isNearDesk(playerX, floorY, playerZ)) {
            enterHideUnderDesk()
        } else {
            _uiState.update { it.copy(isSeated = false, isCrouching = !it.isCrouching) }
        }
    }

    private fun enterHideUnderDesk() {
        playerX = 0.0f
        floorY = HouseMap.BASEMENT_Y
        playerZ = -2.35f
        yaw = Math.PI.toFloat() // Face outwards under the desk toward the basement stairs!
        pitch = -0.02f
        _uiState.update {
            it.copy(
                isHiding = true,
                isSeated = false,
                isCrouching = true,
                showRadioConsole = false,
                showTablet = false,
                showMapInspect = false,
                showPhotoInspect = false,
                flashlightOn = false
            )
        }
        if (_uiState.value.settings.micStealthEnabled && micMonitor.hasPermission()) {
            micMonitor.start()
        }
        if (_uiState.value.phase == GamePhase.INTRUDERS_INCOMING) {
            startSiegeUnderDesk()
        }
    }

    fun interact() {
        val state = _uiState.value
        if (state.screen != AppScreen.PLAYING || state.isPaused) return
        if (state.showRadioConsole || state.showTablet || state.showMapInspect || state.showPhotoInspect) {
            closeOverlays()
            return
        }
        if (state.isHiding) {
            toggleCrouchOrHide()
            return
        }
        val prompt = state.activePrompt ?: return
        soundEngine.playClick()
        handActionPulse = 1.0f

        when (prompt) {
            InteractableType.RADIO -> {
                val p = state.phase
                if (p == GamePhase.BOOTH_IDLE || p == GamePhase.RADIO_TUNING) {
                    _uiState.update { it.copy(phase = GamePhase.RADIO_TUNING, showRadioConsole = true) }
                    soundEngine.radioStaticLevel = 0.45f
                } else if (p in listOf(GamePhase.CALLER_STAGE_1, GamePhase.CALLER_STAGE_2, GamePhase.CALLER_STAGE_3, GamePhase.CALLER_STAGE_4)) {
                    _uiState.update { it.copy(showRadioConsole = true) }
                } else {
                    showSubtitle("speaker_system", "msg_old_pc")
                }
            }
            InteractableType.TABLET -> toggleTablet()
            InteractableType.HIDE_SPOT -> enterHideUnderDesk()
            InteractableType.FAMILY_PHOTO -> {
                _uiState.update { it.copy(showPhotoInspect = true) }
                showSubtitle("speaker_host", "msg_photo_inspect", isHost = true, speak = true)
            }
            InteractableType.WALL_MAP -> {
                _uiState.update { it.copy(showMapInspect = true) }
                showSubtitle("speaker_host", "msg_map_inspect", isHost = true, speak = true)
            }
            InteractableType.OLD_PHONE -> {
                showSubtitle("speaker_system", "msg_old_phone")
            }
            InteractableType.OLD_PC -> {
                showSubtitle("speaker_system", "msg_old_pc")
            }
            InteractableType.FRONT_DOOR -> {
                soundEngine.playKnock(0f)
                showSubtitle("speaker_host", "msg_door_locked", isHost = true, speak = true)
            }
            InteractableType.FLASHLIGHT -> {
                _uiState.update { it.copy(hasFlashlight = true, flashlightOn = true) }
                showSubtitle("speaker_system", "msg_got_flashlight")
                saveProgressLocal()
            }
            InteractableType.FOOD -> {
                if (state.foodCount > 0) {
                    _uiState.update {
                        it.copy(
                            foodCount = it.foodCount - 1,
                            hunger = (it.hunger + 42f).coerceAtMost(100f),
                            awakeEnergy = (it.awakeEnergy + 22f).coerceAtMost(100f)
                        )
                    }
                    showSubtitle("speaker_host", "msg_ate_food", isHost = true, speak = true)
                    saveProgressLocal()
                }
            }
            InteractableType.WATER -> {
                if (state.waterCount > 0) {
                    _uiState.update {
                        it.copy(
                            waterCount = it.waterCount - 1,
                            thirst = (it.thirst + 48f).coerceAtMost(100f),
                            awakeEnergy = (it.awakeEnergy + 18f).coerceAtMost(100f)
                        )
                    }
                    showSubtitle("speaker_host", "msg_drank_water", isHost = true, speak = true)
                    saveProgressLocal()
                }
            }
            InteractableType.HAMMER -> {
                _uiState.update { it.copy(hasHammer = true) }
                showSubtitle("speaker_system", "msg_got_hammer")
                saveProgressLocal()
            }
            InteractableType.PLANKS -> {
                if (state.plankCount < 3) {
                    _uiState.update { it.copy(plankCount = (it.plankCount + 1).coerceAtMost(3)) }
                    showSubtitle("speaker_system", "msg_got_plank")
                    saveProgressLocal()
                }
            }
            InteractableType.WINDOW_1 -> tryBoardWindow(0)
            InteractableType.WINDOW_2 -> tryBoardWindow(1)
            InteractableType.WINDOW_3 -> tryBoardWindow(2)
        }
    }

    private fun tryBoardWindow(index: Int) {
        val state = _uiState.value
        if (!windowsBrokenArr[index]) {
            showSubtitle("speaker_system", "prompt_window_intact")
            return
        }
        if (windowsBoardedArr[index]) {
            showSubtitle("speaker_system", "prompt_window_boarded")
            return
        }
        if (!state.hasHammer) {
            showSubtitle("speaker_system", "prompt_need_hammer")
            return
        }
        if (state.plankCount <= 0) {
            showSubtitle("speaker_system", "prompt_need_plank")
            return
        }
        windowsBoardedArr[index] = true
        soundEngine.playHammerStrike()
        vibratePulse(90)
        val remainingPlanks = state.plankCount - 1
        val boardedCount = windowsBoardedArr.count { it }
        _uiState.update {
            it.copy(
                plankCount = remainingPlanks,
                windowsBoarded = windowsBoardedArr.toList(),
                windowsFixedCount = boardedCount
            )
        }
        if (boardedCount >= 3) {
            soundEngine.tensionLevel = 0.25f
            _uiState.update { it.copy(phase = GamePhase.SURVIVAL_WATCH) }
            showSubtitle("speaker_host", "msg_all_windows_fixed", isHost = true, speak = true)
        } else {
            showSubtitle("speaker_system", "msg_window_fixed")
        }
        saveProgressLocal()
    }

    // ===== RADIO 99.0 TUNING & BRANCHING CALLER STORY =====
    fun updateTunedFrequency(freq: Float) {
        val clamped = freq.coerceIn(88.0f, 108.0f)
        val dist = abs(clamped - 99.0f)
        soundEngine.radioStaticLevel = (dist / 8f).coerceIn(0.04f, 0.72f)
        if (!_uiState.value.signalLocked && dist <= 0.35f) {
            lockRadioSignal99()
        } else {
            _uiState.update { it.copy(tunedFrequency = clamped) }
        }
    }

    private fun lockRadioSignal99() {
        soundEngine.playClick()
        soundEngine.radioStaticLevel = 0.06f
        soundEngine.tensionLevel = 0.34f
        val lang = _uiState.value.settings.language
        val line = Localization.t(lang, "caller_s1")
        _uiState.update {
            it.copy(
                tunedFrequency = 99.0f,
                signalLocked = true,
                phase = GamePhase.CALLER_STAGE_1,
                callerLine = line,
                radioChoices = buildChoicesForStage(1, lang)
            )
        }
        showSubtitle("speaker_host", "msg_host_lock", isHost = true, speak = false)
        voiceEngine.speak(line, lang, isCaller = true, muted = _uiState.value.settings.musicMuted)
        saveProgressLocal()
    }

    fun selectRadioChoice(choice: RadioChoice) {
        val state = _uiState.value
        val lang = state.settings.language
        soundEngine.playClick()
        val newMistakes = state.callerMistakes + if (choice.correct) 0 else 1

        if (choice.nextStage == 99) {
            // End of radio call — Intruders shatter windows & arrive!
            val saved = newMistakes <= 1
            _uiState.update {
                it.copy(
                    showRadioConsole = false,
                    callerSaved = saved,
                    callerMistakes = newMistakes,
                    phase = GamePhase.INTRUDERS_INCOMING,
                    intruderAlertActive = true,
                    intruderLocation = CameraFeedId.CAM_01_EXTERIOR
                )
            }
            incomingTimer = 11.0f
            soundEngine.radioStaticLevel = 0.0f
            soundEngine.tensionLevel = 0.85f
            soundEngine.playGlassBreak()
            vibratePulse(280)
            showSubtitle("speaker_host", "msg_intruders_incoming", isHost = true, isAlert = true, speak = true)
            saveProgressLocal()
            return
        }

        // Speak protagonist's line briefly then switch to caller reply
        voiceEngine.speak(choice.label, lang, isCaller = false, muted = state.settings.musicMuted)
        val nextKey = when (choice.nextStage) {
            2 -> if (choice.correct) "caller_s2_good" else "caller_s2_bad"
            3 -> if (choice.correct) "caller_s3_good" else "caller_s3_bad"
            else -> if (choice.correct) "caller_s4_good" else "caller_s4_bad"
        }
        val nextPhase = when (choice.nextStage) {
            2 -> GamePhase.CALLER_STAGE_2
            3 -> GamePhase.CALLER_STAGE_3
            else -> GamePhase.CALLER_STAGE_4
        }
        val callerText = Localization.t(lang, nextKey)
        _uiState.update {
            it.copy(
                phase = nextPhase,
                callerMistakes = newMistakes,
                callerLine = callerText,
                radioChoices = buildChoicesForStage(choice.nextStage, lang)
            )
        }
        showSubtitle("speaker_caller", nextKey, isCaller = true, speak = false)
        viewModelScope.launch {
            delay(1400)
            if (_uiState.value.showRadioConsole && _uiState.value.phase == nextPhase) {
                voiceEngine.speak(callerText, lang, isCaller = true, muted = _uiState.value.settings.musicMuted)
            }
        }
    }

    private fun buildChoicesForStage(stage: Int, lang: GameLanguage): List<RadioChoice> = when (stage) {
        1 -> listOf(
            RadioChoice("c1_1", Localization.t(lang, "c1_opt1"), 2, true),
            RadioChoice("c1_2", Localization.t(lang, "c1_opt2"), 2, false)
        )
        2 -> listOf(
            RadioChoice("c2_1", Localization.t(lang, "c2_opt1"), 3, true),
            RadioChoice("c2_2", Localization.t(lang, "c2_opt2"), 3, false)
        )
        3 -> listOf(
            RadioChoice("c3_1", Localization.t(lang, "c3_opt1"), 4, true),
            RadioChoice("c3_2", Localization.t(lang, "c3_opt2"), 4, false)
        )
        else -> listOf(
            RadioChoice("c4_end", Localization.t(lang, "c4_end"), 99, true)
        )
    }

    private fun startSiegeUnderDesk() {
        dangerMeter = 0f
        siegeKnockTimer = 1.6f
        _uiState.update {
            it.copy(
                phase = GamePhase.HIDE_UNDER_DESK,
                siegeRound = 1,
                siegeRoundProgress = 0f,
                dangerMeter = 0f,
                intruderAlertActive = true,
                intruderLocation = CameraFeedId.CAM_04_STAIRS
            )
        }
        soundEngine.tensionLevel = 0.96f
        soundEngine.playKnock(-0.8f)
        vibratePulse(180)
    }

    private fun finishSiegeAndBreakWindows() {
        micMonitor.stop()
        for (i in 0 until 3) {
            windowsBrokenArr[i] = true
            windowsBoardedArr[i] = false
        }
        soundEngine.tensionLevel = 0.36f
        _uiState.update {
            it.copy(
                phase = GamePhase.REPAIR_WINDOWS,
                intruderAlertActive = false,
                windowsBroken = windowsBrokenArr.toList(),
                windowsBoarded = windowsBoardedArr.toList(),
                dangerMeter = 0f,
                siegeRound = 0,
                holdingBreathFallback = false
            )
        }
        showSubtitle("speaker_host", "msg_intruders_left", isHost = true, speak = true)
        saveProgressLocal()
    }

    fun saveProgressLocal(showBadge: Boolean = true) {
        val state = _uiState.value
        val s = state.settings
        var brokenMask = 0
        var boardedMask = 0
        for (i in 0 until 3) {
            if (windowsBrokenArr[i]) brokenMask = brokenMask or (1 shl i)
            if (windowsBoardedArr[i]) boardedMask = boardedMask or (1 shl i)
        }
        viewModelScope.launch {
            repository.save(
                GameSaveEntity(
                    hasActiveGame = state.screen == AppScreen.PLAYING || state.hasLocalSave,
                    phaseName = state.phase.name,
                    playerX = playerX,
                    playerY = floorY,
                    playerZ = playerZ,
                    yaw = yaw,
                    isSeated = state.isSeated,
                    tunedFrequency = state.tunedFrequency,
                    signalLocked = state.signalLocked,
                    callerMistakes = state.callerMistakes,
                    callerSaved = state.callerSaved,
                    stamina = state.stamina,
                    hunger = state.hunger,
                    thirst = state.thirst,
                    awakeEnergy = state.awakeEnergy,
                    hasFlashlight = state.hasFlashlight,
                    flashlightOn = state.flashlightOn,
                    hasHammer = state.hasHammer,
                    plankCount = state.plankCount,
                    foodCount = state.foodCount,
                    waterCount = state.waterCount,
                    windowsBrokenMask = brokenMask,
                    windowsBoardedMask = boardedMask,
                    gameMinutesElapsed = state.gameMinutesElapsed,
                    siegeRound = state.siegeRound,
                    languageCode = s.language.code,
                    qualityOrdinal = s.quality.ordinal,
                    musicMuted = s.musicMuted,
                    inverseHeadphoneAudio = s.inverseHeadphoneAudio,
                    micStealthEnabled = s.micStealthEnabled,
                    lookSensitivity = s.lookSensitivity,
                    showTouchControls = s.showTouchControls
                )
            )
            if (showBadge) {
                _uiState.update { it.copy(saveFlash = true, hasLocalSave = true) }
                delay(1500)
                _uiState.update { it.copy(saveFlash = false) }
            }
        }
    }

    private fun showSubtitle(
        speakerKey: String,
        textKey: String,
        isHost: Boolean = false,
        isCaller: Boolean = false,
        isAlert: Boolean = false,
        speak: Boolean = false
    ) {
        val lang = _uiState.value.settings.language
        val msg = Localization.t(lang, textKey)
        _uiState.update {
            it.copy(
                subtitle = SubtitleMessage(
                    speaker = Localization.t(lang, speakerKey),
                    text = msg,
                    isAlert = isAlert,
                    isCaller = isCaller,
                    isHost = isHost
                )
            )
        }
        subtitleClearTimer = if (isAlert) 6.5f else 5.2f
        if (speak) {
            voiceEngine.speak(msg, lang, isCaller = isCaller, muted = _uiState.value.settings.musicMuted)
        }
    }

    private fun triggerEnding(phase: GamePhase, reasonKey: String) {
        micMonitor.stop()
        soundEngine.tensionLevel = 0.08f
        _uiState.update {
            it.copy(
                phase = phase,
                endingReasonKey = reasonKey,
                isHiding = false,
                showRadioConsole = false,
                showTablet = false,
                intruderAlertActive = false
            )
        }
        saveProgressLocal(showBadge = false)
    }

    private fun startSimulationLoop() {
        simJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNs = nowNs

                val state = _uiState.value
                if (state.screen == AppScreen.PLAYING && !state.isPaused &&
                    state.phase !in listOf(GamePhase.ENDING_SAFE, GamePhase.ENDING_CAUGHT, GamePhase.ENDING_SLEEP)
                ) {
                    stepSimulation(dt, state)
                } else {
                    // Gently push booth preview camera even on Menu / Intro!
                    flickerPhase += dt * 4.5f
                    pushMenuRenderState()
                }
                delay(16)
            }
        }
    }

    private fun stepSimulation(dt: Float, state: GameUiState) {
        flickerPhase += dt * 6.0f
        if (handActionPulse > 0f) {
            handActionPulse = (handActionPulse - dt * 3.8f).coerceAtLeast(0f)
        }
        if (subtitleClearTimer > 0f) {
            subtitleClearTimer -= dt
            if (subtitleClearTimer <= 0f) {
                _uiState.update { it.copy(subtitle = null) }
            }
        }

        // Day / Night cycle (1 real second ≈ 1.4 in-game minutes)
        val nextMinutes = state.gameMinutesElapsed + dt * 1.4f
        val dayProgress = ((nextMinutes % (24f * 60f)) / (24f * 60f))
        val hour = ((nextMinutes / 60f) % 24f).toInt()
        val isNight = hour >= 20 || hour < 6

        // If player survives until 06:00 AM after boarding windows -> Safe Ending!
        if (state.phase == GamePhase.SURVIVAL_WATCH && hour in 6..11) {
            triggerEnding(GamePhase.ENDING_SAFE, "end_safe_desc")
            return
        }

        // Survival meters drain (hunger, thirst, sleepiness)
        var hunger = (state.hunger - dt * 0.22f).coerceAtLeast(0f)
        var thirst = (state.thirst - dt * 0.28f).coerceAtLeast(0f)
        val fatigueDrain = if (hunger < 20f || thirst < 20f) 0.55f else 0.14f
        var awake = (state.awakeEnergy - dt * fatigueDrain).coerceAtLeast(0f)
        if (awake < 22f && sleepyWarnCooldown <= 0f) {
            sleepyWarnCooldown = 20f
            showSubtitle("speaker_host", "msg_sleepy_warn", isHost = true, isAlert = true, speak = true)
        }
        if (sleepyWarnCooldown > 0f) sleepyWarnCooldown -= dt
        if (awake <= 0.1f) {
            triggerEnding(GamePhase.ENDING_SLEEP, "end_sleep_desc")
            return
        }

        // Movement & Stamina
        var stamina = state.stamina
        var isExhausted = state.isExhausted
        val canMove = !state.isHiding && !state.showRadioConsole && !state.showTablet &&
            !state.showMapInspect && !state.showPhotoInspect

        var isSprintingNow = false
        if (canMove && (abs(moveInputX) > 0.06f || abs(moveInputY) > 0.06f)) {
            val mag = sqrt(moveInputX * moveInputX + moveInputY * moveInputY).coerceAtMost(1f)
            val wantsSprint = sprintInput && !state.isCrouching && !isExhausted && stamina > 4f
            isSprintingNow = wantsSprint
            val speed = when {
                wantsSprint -> 4.35f
                state.isCrouching -> 1.45f
                else -> 2.55f
            }
            if (wantsSprint) {
                stamina = (stamina - dt * 22f).coerceAtLeast(0f)
                if (stamina <= 0.5f) {
                    isExhausted = true
                    showSubtitle("speaker_system", "msg_exhausted")
                }
            } else {
                stamina = (stamina + dt * 9f).coerceAtMost(100f)
                if (isExhausted && stamina > 32f) isExhausted = false
            }

            // Camera-relative movement
            val forwardX = sin(yaw)
            val forwardZ = -cos(yaw)
            val rightX = cos(yaw)
            val rightZ = sin(yaw)
            val dx = (forwardX * (-moveInputY) + rightX * moveInputX) * speed * dt
            val dz = (forwardZ * (-moveInputY) + rightZ * moveInputX) * speed * dt

            val (rx, rz) = HouseMap.resolveMovement(playerX, playerZ, playerX + dx, playerZ + dz, floorY)
            playerX = rx
            playerZ = rz
            floorY = HouseMap.computeFloorHeight(playerX, playerZ, floorY)
            moveAmount = mag
            bobPhase += dt * (if (wantsSprint) 14f else 9f)
            stepAccum += dt * (if (wantsSprint) 2.6f else 1.6f)
            if (stepAccum >= 1f) {
                stepAccum = 0f
                soundEngine.playFootstep(0f)
            }
        } else {
            moveAmount = 0f
            stamina = (stamina + dt * 14f).coerceAtMost(100f)
            if (isExhausted && stamina > 32f) isExhausted = false
        }

        // Intruder arrival & hiding stealth logic
        var siegeRound = state.siegeRound
        var siegeProgress = state.siegeRoundProgress
        if (state.phase == GamePhase.INTRUDERS_INCOMING) {
            incomingTimer -= dt
            heartbeatAccum += dt
            if (heartbeatAccum >= 1.15f) {
                heartbeatAccum = 0f
                soundEngine.playHeartbeat()
            }
            if (incomingTimer <= 0f) {
                if (state.isHiding) {
                    startSiegeUnderDesk()
                } else {
                    triggerEnding(GamePhase.ENDING_CAUGHT, "end_caught_desc")
                    return
                }
            }
        } else if (state.phase == GamePhase.HIDE_UNDER_DESK) {
            siegeProgress += dt / 9.5f // Each tense round lasts ~9.5s
            siegeKnockTimer -= dt
            if (siegeKnockTimer <= 0f) {
                siegeKnockTimer = 2.8f + Random.nextFloat() * 1.8f
                val pan = if (Random.nextBoolean()) -0.85f else 0.85f
                soundEngine.playFootstep(pan)
                if (Random.nextFloat() < 0.45f) soundEngine.playKnock(pan)
                vibratePulse(110)
            }
            heartbeatAccum += dt
            if (heartbeatAccum >= (0.95f - dangerMeter * 0.4f).coerceAtLeast(0.45f)) {
                heartbeatAccum = 0f
                soundEngine.playHeartbeat()
            }

            // Real microphone silence detection OR quiet hold-breath fallback
            val usingRealMic = state.settings.micStealthEnabled && state.micPermissionGranted
            val noisy = if (usingRealMic) {
                currentMicLevel > 0.36f
            } else {
                !state.holdingBreathFallback
            }

            if (!state.isHiding) {
                dangerMeter = (dangerMeter + dt * 0.55f).coerceAtMost(1f)
            } else if (noisy) {
                dangerMeter = (dangerMeter + dt * (if (usingRealMic) 0.42f else 0.16f)).coerceAtMost(1f)
            } else {
                dangerMeter = (dangerMeter - dt * 0.18f).coerceAtLeast(0f)
            }

            if (dangerMeter >= 0.99f) {
                triggerEnding(GamePhase.ENDING_CAUGHT, "end_caught_desc")
                return
            }

            if (siegeProgress >= 1f) {
                siegeProgress = 0f
                siegeRound += 1
                if (siegeRound > state.siegeTotalRounds) {
                    finishSiegeAndBreakWindows()
                    return
                } else {
                    soundEngine.playKnock(if (siegeRound % 2 == 0) 0.9f else -0.9f)
                }
            }
        }

        // Compute context interactable prompt
        val prompt = HouseMap.findBestInteractable(
            playerX, floorY, playerZ, yaw, state.isHiding,
            state.hasFlashlight, state.hasHammer, state.foodCount, state.waterCount
        )

        val eyeTargetOffset = when {
            state.isHiding -> HouseMap.PLAYER_EYE_HIDING
            state.isSeated -> HouseMap.PLAYER_EYE_SEATED
            state.isCrouching -> HouseMap.PLAYER_EYE_CROUCH
            else -> HouseMap.PLAYER_EYE_STANDING
        }
        val eyeY = floorY + eyeTargetOffset

        // Push 3D state to OpenGL Renderer
        val heldItem = when {
            state.showRadioConsole -> HeldItem.MICROPHONE
            state.hasFlashlight && state.flashlightOn -> HeldItem.FLASHLIGHT
            state.plankCount > 0 && state.phase == GamePhase.REPAIR_WINDOWS -> HeldItem.WOOD_PLANK
            state.hasHammer -> HeldItem.HAMMER
            else -> HeldItem.NONE
        }
        val flicker = if (state.phase == GamePhase.HIDE_UNDER_DESK || state.phase == GamePhase.INTRUDERS_INCOMING) {
            0.55f + 0.45f * sin(flickerPhase * 5.2f) * sin(flickerPhase * 1.9f)
        } else {
            0.90f + 0.10f * sin(flickerPhase * 0.7f)
        }
        intruderTimer += dt
        val intruderActive = state.phase == GamePhase.INTRUDERS_INCOMING || state.phase == GamePhase.HIDE_UNDER_DESK
        val intrX = if (state.phase == GamePhase.HIDE_UNDER_DESK) sin(intruderTimer * 0.9f) * 2.1f else -2.8f
        val intrY = if (state.phase == GamePhase.HIDE_UNDER_DESK) 0.0f else HouseMap.UPPER_Y
        val intrZ = if (state.phase == GamePhase.HIDE_UNDER_DESK) 1.4f + cos(intruderTimer * 0.5f) * 0.8f else -4.9f

        renderStateRef?.set(
            WorldRenderState(
                playerX = playerX,
                playerY = eyeY,
                playerZ = playerZ,
                yaw = yaw,
                pitch = pitch,
                isSeated = state.isSeated,
                isCrouching = state.isCrouching,
                isHiding = state.isHiding,
                isSprinting = isSprintingNow,
                moveBobPhase = bobPhase,
                moveAmount = moveAmount,
                heldItem = heldItem,
                hasFlashlight = state.hasFlashlight,
                flashlightOn = state.flashlightOn,
                hasHammer = state.hasHammer,
                plankCount = state.plankCount,
                windowsBroken = windowsBrokenArr.copyOf(),
                windowsBoarded = windowsBoardedArr.copyOf(),
                dayProgress = dayProgress,
                quality = state.settings.quality,
                intruderActive = intruderActive,
                intruderPosX = intrX,
                intruderPosY = intrY,
                intruderPosZ = intrZ,
                flickerIntensity = flicker.coerceIn(0.32f, 1.0f),
                handActionPulse = handActionPulse
            )
        )

        // Throttle Compose UI updates to ~15 Hz so 3D rendering stays silky smooth!
        uiSyncAccum += dt
        if (uiSyncAccum >= 0.065f) {
            uiSyncAccum = 0f
            _uiState.update {
                it.copy(
                    stamina = stamina,
                    hunger = hunger,
                    thirst = thirst,
                    awakeEnergy = awake,
                    isExhausted = isExhausted,
                    isSprinting = isSprintingNow,
                    activePrompt = prompt,
                    gameMinutesElapsed = nextMinutes,
                    formattedDateTime = Localization.formatGameDateTime(nextMinutes, it.settings.language),
                    isNight = isNight,
                    currentZoneKey = HouseMap.getZoneKey(playerX, floorY, playerZ),
                    siegeRound = siegeRound,
                    siegeRoundProgress = siegeProgress,
                    micLevel = currentMicLevel,
                    dangerMeter = dangerMeter,
                    isHoldingQuiet = it.holdingBreathFallback || (it.micPermissionGranted && currentMicLevel < 0.3f)
                )
            }
        }

        // Periodic local auto-save every 25s
        autoSaveAccum += dt
        if (autoSaveAccum >= 25f) {
            autoSaveAccum = 0f
            saveProgressLocal(showBadge = true)
        }
    }

    private fun pushMenuRenderState() {
        renderStateRef?.set(
            WorldRenderState(
                playerX = sin(flickerPhase * 0.08f) * 0.45f,
                playerY = 1.28f,
                playerZ = -1.0f,
                yaw = sin(flickerPhase * 0.06f) * 0.14f,
                pitch = -0.09f,
                isSeated = true,
                dayProgress = 0.96f,
                quality = _uiState.value.settings.quality,
                flickerIntensity = 0.88f + 0.12f * sin(flickerPhase * 1.4f)
            )
        )
    }

    private fun vibratePulse(ms: Long) {
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        simJob?.cancel()
        micMonitor.stop()
        soundEngine.stopAmbient()
        voiceEngine.shutdown()
    }
}
