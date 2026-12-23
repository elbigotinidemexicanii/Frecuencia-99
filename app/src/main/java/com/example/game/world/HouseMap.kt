package com.example.game.world

import com.example.game.model.InteractableType
import kotlin.math.abs
import kotlin.math.sqrt

data class BoxCollider(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float
)

data class InteractableSpot(
    val type: InteractableType,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 1.65f,
    val floorOnly: Int = 0 // 0=basement, 1=upper, -1=both
)

/**
 * Spatial layout for the two-floor house (strictly enclosed — player cannot leave):
 *
 * BASEMENT (y = 0.0 to 2.5):
 *   x: -4.2 to +4.2
 *   z: -4.2 to +4.0
 *   Radio desk centered at (0.0, 0.0, -2.55)
 *   Stairs climbing UP along East wall: x in [2.6, 4.1], z from -0.2 (y=0.0) to +3.4 (y=2.7)
 *
 * UPPER FLOOR (y = 2.7 to 5.4):
 *   Living Room: x: -4.4 to +1.0, z: -4.2 to +0.8 (3 breakable windows on North/West walls)
 *   Kitchen:     x: +1.0 to +4.4, z: -4.2 to -0.3 (flashlight, food, water!)
 *   Hallway:     x: -4.4 to +4.4, z: +0.8 to +3.8 (locked front door at x=0, z=3.7)
 */
object HouseMap {
    const val BASEMENT_Y = 0.0f
    const val UPPER_Y = 2.7f
    const val PLAYER_EYE_STANDING = 1.56f
    const val PLAYER_EYE_CROUCH = 0.92f
    const val PLAYER_EYE_SEATED = 1.24f
    const val PLAYER_EYE_HIDING = 0.56f
    const val PLAYER_RADIUS = 0.32f

    // Window centers (upper floor Living Room)
    val WINDOW_POSITIONS = listOf(
        Triple(-2.8f, UPPER_Y + 1.45f, -4.15f), // Window 1 (North-West living)
        Triple(-0.6f, UPPER_Y + 1.45f, -4.15f), // Window 2 (North-Center living)
        Triple(-4.35f, UPPER_Y + 1.45f, -1.6f)  // Window 3 (West living)
    )

    val INTERACTABLES = listOf(
        // Basement radio desk
        InteractableSpot(InteractableType.RADIO, 0.35f, 0.95f, -2.55f, 1.85f, 0),
        InteractableSpot(InteractableType.TABLET, -0.75f, 0.92f, -2.35f, 1.80f, 0),
        InteractableSpot(InteractableType.OLD_PC, -0.15f, 1.05f, -2.75f, 1.65f, 0),
        InteractableSpot(InteractableType.OLD_PHONE, 0.92f, 0.85f, -2.25f, 1.55f, 0),
        InteractableSpot(InteractableType.FAMILY_PHOTO, -1.05f, 0.98f, -2.65f, 1.55f, 0),
        InteractableSpot(InteractableType.WALL_MAP, -2.35f, 1.55f, -4.0f, 2.0f, 0),
        InteractableSpot(InteractableType.HIDE_SPOT, 0.0f, 0.45f, -2.25f, 1.95f, 0),

        // Upper floor hallway — locked front door
        InteractableSpot(InteractableType.FRONT_DOOR, -0.4f, UPPER_Y + 1.2f, 3.65f, 1.85f, 1),

        // Living room — hammer, planks, 3 breakable windows
        InteractableSpot(InteractableType.HAMMER, -1.6f, UPPER_Y + 0.65f, -0.8f, 1.65f, 1),
        InteractableSpot(InteractableType.PLANKS, -3.55f, UPPER_Y + 0.35f, 0.35f, 1.75f, 1),
        InteractableSpot(InteractableType.WINDOW_1, -2.8f, UPPER_Y + 1.35f, -3.65f, 1.85f, 1),
        InteractableSpot(InteractableType.WINDOW_2, -0.6f, UPPER_Y + 1.35f, -3.65f, 1.85f, 1),
        InteractableSpot(InteractableType.WINDOW_3, -3.85f, UPPER_Y + 1.35f, -1.6f, 1.85f, 1),

        // Kitchen — flashlight, food, water
        InteractableSpot(InteractableType.FLASHLIGHT, 2.2f, UPPER_Y + 0.98f, -3.55f, 1.75f, 1),
        InteractableSpot(InteractableType.FOOD, 3.45f, UPPER_Y + 0.98f, -3.55f, 1.75f, 1),
        InteractableSpot(InteractableType.WATER, 2.85f, UPPER_Y + 0.92f, -1.85f, 1.75f, 1)
    )

    // Solid furniture collision boxes (walls are checked analytically per floor)
    private val FURNITURE_COLLIDERS = listOf(
        // Basement radio desk
        BoxCollider(-1.35f, 1.35f, 0.0f, 1.2f, -3.05f, -2.05f),
        // Basement shelves (West & East)
        BoxCollider(-4.15f, -3.3f, 0.0f, 2.1f, -3.4f, -1.4f),
        BoxCollider(3.2f, 4.15f, 0.0f, 2.0f, -3.6f, -1.8f),
        // Living room sofa
        BoxCollider(-3.2f, -1.0f, UPPER_Y, UPPER_Y + 1.0f, 0.05f, 0.85f),
        // Living room coffee table (where hammer rests)
        BoxCollider(-2.25f, -1.05f, UPPER_Y, UPPER_Y + 0.6f, -1.25f, -0.5f),
        // Living room TV stand
        BoxCollider(-4.2f, -3.4f, UPPER_Y, UPPER_Y + 0.9f, -3.5f, -2.4f),
        // Kitchen North counter
        BoxCollider(1.3f, 4.2f, UPPER_Y, UPPER_Y + 1.0f, -4.1f, -3.2f),
        // Kitchen fridge
        BoxCollider(3.45f, 4.35f, UPPER_Y, UPPER_Y + 2.0f, -2.5f, -1.6f),
        // Kitchen dining table
        BoxCollider(2.1f, 3.25f, UPPER_Y, UPPER_Y + 0.9f, -2.3f, -1.45f)
    )

    fun computeFloorHeight(x: Float, z: Float, currentFloorY: Float): Float {
        // Stairwell ramp along East side: x in [2.45, 4.25], z in [-0.2, 3.2]
        if (x in 2.45f..4.25f && z in -0.25f..3.35f) {
            val t = ((z - (-0.2f)) / 3.4f).coerceIn(0f, 1f)
            return BASEMENT_Y + t * UPPER_Y
        }
        // Keep floor sticky if outside stairs
        return if (currentFloorY > 1.35f) UPPER_Y else BASEMENT_Y
    }

    fun resolveMovement(
        oldX: Float,
        oldZ: Float,
        newX: Float,
        newZ: Float,
        currentFloorY: Float
    ): Pair<Float, Float> {
        var rx = newX
        var rz = newZ
        val onStairs = rx in 2.45f..4.25f && rz in -0.35f..3.45f

        if (currentFloorY < 1.35f && !onStairs) {
            // Basement strictly enclosed
            rx = rx.coerceIn(-4.0f + PLAYER_RADIUS, 4.0f - PLAYER_RADIUS)
            rz = rz.coerceIn(-4.0f + PLAYER_RADIUS, 3.65f - PLAYER_RADIUS)
            // Stair opening wall safety (except ramp mouth at z=-0.25)
            if (oldX < 2.45f && rx >= 2.45f && rz > 0.25f) {
                rx = 2.44f
            }
        } else if (onStairs) {
            rx = rx.coerceIn(2.65f, 3.98f)
            rz = rz.coerceIn(-0.45f, 3.48f)
        } else {
            // Upper floor strictly enclosed (cannot exit through front door or windows!)
            rx = rx.coerceIn(-4.2f + PLAYER_RADIUS, 4.2f - PLAYER_RADIUS)
            rz = rz.coerceIn(-3.95f + PLAYER_RADIUS, 3.55f - PLAYER_RADIUS)
            // Prevent falling sideways into stairwell shaft unless entering at top (z > 2.4)
            if (rx > 2.38f && rz > -0.25f && rz < 2.35f) {
                if (oldX <= 2.38f) {
                    rx = 2.37f
                } else if (oldZ <= -0.25f) {
                    rz = -0.26f
                }
            }
            // Kitchen / Living room divider partial wall at x=1.0, z in [-4.2, -1.6]
            if (rz < -1.55f && ((oldX < 1.0f && rx >= 1.0f - PLAYER_RADIUS) || (oldX >= 1.0f && rx < 1.0f + PLAYER_RADIUS))) {
                rx = if (oldX < 1.0f) 1.0f - PLAYER_RADIUS else 1.0f + PLAYER_RADIUS
            }
        }

        // Check furniture colliders for current elevation
        for (box in FURNITURE_COLLIDERS) {
            if (currentFloorY + 0.8f < box.minY || currentFloorY + 0.1f > box.maxY) continue
            val closestX = rx.coerceIn(box.minX, box.maxX)
            val closestZ = rz.coerceIn(box.minZ, box.maxZ)
            val dx = rx - closestX
            val dz = rz - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < PLAYER_RADIUS * PLAYER_RADIUS) {
                val dist = sqrt(distSq)
                if (dist > 0.0001f) {
                    val push = PLAYER_RADIUS - dist
                    rx += (dx / dist) * push
                    rz += (dz / dist) * push
                } else {
                    rx = oldX
                    rz = oldZ
                }
            }
        }

        return Pair(rx, rz)
    }

    fun getZoneKey(x: Float, y: Float, z: Float): String {
        if (y < 0.7f) return "zone_basement"
        if (y in 0.7f..2.2f) return "zone_stairs"
        return when {
            z > 1.1f -> "zone_hallway"
            x >= 1.0f -> "zone_kitchen"
            else -> "zone_living"
        }
    }

    fun findBestInteractable(
        playerX: Float,
        floorY: Float,
        playerZ: Float,
        yaw: Float,
        isHiding: Boolean,
        hasFlashlight: Boolean,
        hasHammer: Boolean,
        foodCount: Int,
        waterCount: Int
    ): InteractableType? {
        if (isHiding) return InteractableType.HIDE_SPOT

        val lookX = kotlin.math.sin(yaw)
        val lookZ = -kotlin.math.cos(yaw)
        val playerFloor = if (floorY > 1.35f) 1 else 0

        var bestType: InteractableType? = null
        var bestScore = Float.MAX_VALUE

        for (spot in INTERACTABLES) {
            if (spot.floorOnly != -1 && spot.floorOnly != playerFloor) continue
            if (spot.type == InteractableType.FLASHLIGHT && hasFlashlight) continue
            if (spot.type == InteractableType.HAMMER && hasHammer) continue
            if (spot.type == InteractableType.FOOD && foodCount <= 0) continue
            if (spot.type == InteractableType.WATER && waterCount <= 0) continue

            val dx = spot.x - playerX
            val dz = spot.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > spot.radius) continue

            val invD = if (dist > 0.001f) 1f / dist else 1f
            val dot = (dx * invD) * lookX + (dz * invD) * lookZ
            if (dot < 0.25f && dist > 0.85f) continue

            // Favor items centered in view & close
            val score = dist - dot * 0.85f
            if (score < bestScore) {
                bestScore = score
                bestType = spot.type
            }
        }
        return bestType
    }

    fun isNearDesk(x: Float, floorY: Float, z: Float): Boolean {
        return floorY < 0.8f && abs(x) < 1.85f && z in -2.6f..-0.6f
    }
}
