package com.example

import android.Manifest
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.game.model.AppScreen
import com.example.game.model.GamePhase
import com.example.game.world.HorrorGLRenderer
import com.example.ui.ControlsInfoDialog
import com.example.ui.EndOverlay
import com.example.ui.GameHudOverlay
import com.example.ui.InspectImageOverlay
import com.example.ui.IntroScreen
import com.example.ui.MainMenuScreen
import com.example.ui.PauseOverlay
import com.example.ui.RadioConsoleOverlay
import com.example.ui.SecurityTabletOverlay
import com.example.ui.SettingsDialog
import com.example.ui.theme.Frecuencia99Theme
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    private var glView: GLSurfaceView? = null
    private lateinit var glRenderer: HorrorGLRenderer

    // Keyboard held states for smooth WASD + arrow movement
    private var keyForward = false
    private var keyBack = false
    private var keyLeft = false
    private var keyRight = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        glRenderer = HorrorGLRenderer(this)
        viewModel.renderStateRef = glRenderer.renderStateRef

        setContent {
            Frecuencia99Theme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                // Runtime microphone permission launcher for real silence stealth under desk
                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.onMicPermissionResult(granted)
                }

                // Request RECORD_AUDIO cleanly when player enters the hiding siege phase
                LaunchedEffect(uiState.phase, uiState.settings.micStealthEnabled) {
                    if (uiState.phase == GamePhase.HIDE_UNDER_DESK &&
                        uiState.settings.micStealthEnabled &&
                        !uiState.micPermissionGranted
                    ) {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                BackHandler(enabled = uiState.screen == AppScreen.PLAYING) {
                    when {
                        uiState.showSettings || uiState.showControlsInfo -> {
                            viewModel.openSettings(false)
                            viewModel.openControlsInfo(false)
                        }
                        uiState.showRadioConsole || uiState.showTablet || uiState.showMapInspect || uiState.showPhotoInspect -> {
                            viewModel.closeOverlays()
                        }
                        else -> viewModel.togglePause()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Always-ready 3D OpenGL ES 2.0 world surface (live preview on Menu, full play in Game)
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(glRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                            }
                        }
                    )

                    when (uiState.screen) {
                        AppScreen.INTRO -> {
                            IntroScreen(
                                language = uiState.settings.language,
                                onFinish = { viewModel.finishIntro() }
                            )
                        }

                        AppScreen.MENU -> {
                            MainMenuScreen(
                                uiState = uiState,
                                onNewGame = { viewModel.startNewGame() },
                                onContinue = { viewModel.continueLocalSave() },
                                onOpenSettings = { viewModel.openSettings(true) },
                                onOpenControls = { viewModel.openControlsInfo(true) },
                                onToggleMute = { viewModel.toggleMusicMute() },
                                onSelectLanguage = { lang ->
                                    viewModel.updateSettings { it.copy(language = lang) }
                                }
                            )
                        }

                        AppScreen.PLAYING -> {
                            GameHudOverlay(
                                uiState = uiState,
                                onMoveInput = { x, y -> viewModel.setMoveInput(x, y) },
                                onLookDelta = { dx, dy -> viewModel.addLookDelta(dx, dy) },
                                onSprintChanged = { active -> viewModel.setSprintInput(active) },
                                onToggleCrouchOrHide = { viewModel.toggleCrouchOrHide() },
                                onInteract = { viewModel.interact() },
                                onToggleFlashlight = { viewModel.toggleFlashlight() },
                                onToggleTablet = { viewModel.toggleTablet() },
                                onToggleMute = { viewModel.toggleMusicMute() },
                                onTogglePause = { viewModel.togglePause() },
                                onHoldBreathChanged = { holding -> viewModel.setHoldBreath(holding) }
                            )

                            if (uiState.showRadioConsole) {
                                RadioConsoleOverlay(
                                    uiState = uiState,
                                    onFrequencyChange = { viewModel.updateTunedFrequency(it) },
                                    onSelectChoice = { viewModel.selectRadioChoice(it) },
                                    onClose = { viewModel.closeOverlays() }
                                )
                            }

                            if (uiState.showTablet) {
                                SecurityTabletOverlay(
                                    uiState = uiState,
                                    onSelectCamera = { viewModel.selectCamera(it) },
                                    onClose = { viewModel.closeOverlays() }
                                )
                            }

                            if (uiState.showMapInspect) {
                                InspectImageOverlay(
                                    language = uiState.settings.language,
                                    isMap = true,
                                    onClose = { viewModel.closeOverlays() }
                                )
                            }

                            if (uiState.showPhotoInspect) {
                                InspectImageOverlay(
                                    language = uiState.settings.language,
                                    isMap = false,
                                    onClose = { viewModel.closeOverlays() }
                                )
                            }

                            if (uiState.isPaused && !uiState.showSettings && !uiState.showControlsInfo) {
                                PauseOverlay(
                                    language = uiState.settings.language,
                                    onResume = { viewModel.togglePause() },
                                    onSave = { viewModel.saveProgressLocal(showBadge = true) },
                                    onSettings = { viewModel.openSettings(true) },
                                    onControls = { viewModel.openControlsInfo(true) },
                                    onMainMenu = { viewModel.returnToMainMenu() }
                                )
                            }

                            if (uiState.phase == GamePhase.ENDING_SAFE ||
                                uiState.phase == GamePhase.ENDING_CAUGHT ||
                                uiState.phase == GamePhase.ENDING_SLEEP
                            ) {
                                EndOverlay(
                                    uiState = uiState,
                                    onRetry = { viewModel.startNewGame() },
                                    onMainMenu = { viewModel.returnToMainMenu() }
                                )
                            }
                        }
                    }

                    // Global Settings & Controls dialogs (accessible from Menu & Pause)
                    if (uiState.showSettings) {
                        SettingsDialog(
                            settings = uiState.settings,
                            onUpdate = { viewModel.updateSettings(it) },
                            onClose = { viewModel.openSettings(false) }
                        )
                    }
                    if (uiState.showControlsInfo) {
                        ControlsInfoDialog(
                            language = uiState.settings.language,
                            onClose = { viewModel.openControlsInfo(false) }
                        )
                    }
                }
            }
        }
    }

    // ===== FULL GAMEPAD ANALOG STICK SUPPORT =====
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val lx = deadZone(event.getAxisValue(MotionEvent.AXIS_X))
            val ly = deadZone(event.getAxisValue(MotionEvent.AXIS_Y))
            viewModel.setMoveInput(lx, ly)

            val rx = deadZone(event.getAxisValue(MotionEvent.AXIS_Z))
            val ry = deadZone(event.getAxisValue(MotionEvent.AXIS_RZ))
            if (abs(rx) > 0f || abs(ry) > 0f) {
                viewModel.addLookDelta(rx * 18f, ry * 12f)
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    // ===== FULL KEYBOARD & GAMEPAD BUTTON SUPPORT =====
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                keyForward = true; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                keyBack = true; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                keyLeft = true; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                keyRight = true; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_BUTTON_L1 -> {
                viewModel.setSprintInput(true); return true
            }
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) viewModel.interact(); return true
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_B -> {
                if (event.repeatCount == 0) viewModel.toggleCrouchOrHide(); return true
            }
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_BUTTON_X -> {
                if (event.repeatCount == 0) viewModel.toggleFlashlight(); return true
            }
            KeyEvent.KEYCODE_T, KeyEvent.KEYCODE_BUTTON_Y -> {
                if (event.repeatCount == 0) viewModel.toggleTablet(); return true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                if (event.repeatCount == 0) viewModel.togglePause(); return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                keyForward = false; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                keyBack = false; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                keyLeft = false; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                keyRight = false; pushKeyboardMove(); return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_BUTTON_L1 -> {
                viewModel.setSprintInput(false); return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun pushKeyboardMove() {
        val x = (if (keyRight) 1f else 0f) - (if (keyLeft) 1f else 0f)
        val y = (if (keyBack) 1f else 0f) - (if (keyForward) 1f else 0f)
        viewModel.setMoveInput(x, y)
    }

    private fun deadZone(value: Float): Float = if (abs(value) < 0.14f) 0f else value

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glView?.onResume()
    }

    override fun onPause() {
        super.onPause()
        glView?.onPause()
        viewModel.saveProgressLocal(showBadge = false)
    }
}
