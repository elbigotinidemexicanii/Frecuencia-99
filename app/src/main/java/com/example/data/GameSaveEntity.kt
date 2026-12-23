package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_save")
data class GameSaveEntity(
    @PrimaryKey val id: Int = 1,
    val hasActiveGame: Boolean = false,
    val phaseName: String = "BOOTH_IDLE",
    val playerX: Float = 0.0f,
    val playerY: Float = 1.25f,
    val playerZ: Float = -1.1f,
    val yaw: Float = 0.0f,
    val isSeated: Boolean = true,
    val tunedFrequency: Float = 88.4f,
    val signalLocked: Boolean = false,
    val callerMistakes: Int = 0,
    val callerSaved: Boolean = false,
    val stamina: Float = 100f,
    val hunger: Float = 82f,
    val thirst: Float = 78f,
    val awakeEnergy: Float = 90f,
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val hasHammer: Boolean = false,
    val plankCount: Int = 0,
    val foodCount: Int = 3,
    val waterCount: Int = 3,
    val windowsBrokenMask: Int = 0,
    val windowsBoardedMask: Int = 0,
    val gameMinutesElapsed: Float = 23f * 60f + 15f,
    val siegeRound: Int = 0,
    // Persisted settings
    val languageCode: String = "es",
    val qualityOrdinal: Int = 1,
    val musicMuted: Boolean = false,
    val inverseHeadphoneAudio: Boolean = true,
    val micStealthEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val showTouchControls: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
