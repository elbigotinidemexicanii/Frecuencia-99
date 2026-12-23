package com.example.game.world

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.GraphicsQuality
import com.example.game.model.HeldItem
import com.example.game.model.WorldRenderState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class HorrorGLRenderer(private val context: Context) : GLSurfaceView.Renderer {

    val renderStateRef = AtomicReference(WorldRenderState())

    private var program = 0
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var uMVP = 0
    private var uModel = 0
    private var uColor = 0
    private var uEmissive = 0
    private var uCamPos = 0
    private var uFlashPos = 0
    private var uFlashDir = 0
    private var uFlashOn = 0
    private var uAmbientColor = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uDeskFlicker = 0
    private var uTime = 0
    private var uTex = 0

    private lateinit var atlas: TextureAtlas
    private val staticMeshes = ArrayList<GpuMesh>()
    private val windowGlassMeshes = ArrayList<GpuMesh>()
    private val windowBrokenMeshes = ArrayList<GpuMesh>()
    private val windowBoardMeshes = ArrayList<GpuMesh>()
    private lateinit var flashlightPropMesh: GpuMesh
    private lateinit var hammerPropMesh: GpuMesh
    private lateinit var plankStackMesh: GpuMesh
    private lateinit var intruderMesh: GpuMesh
    private lateinit var leftHandMesh: GpuMesh
    private lateinit var rightHandMesh: GpuMesh
    private lateinit var heldFlashlightMesh: GpuMesh
    private lateinit var heldHammerMesh: GpuMesh
    private lateinit var heldPlankMesh: GpuMesh
    private lateinit var heldMicMesh: GpuMesh
    private lateinit var heldFoodMesh: GpuMesh
    private lateinit var heldWaterMesh: GpuMesh
    private lateinit var dustBuffer: FloatBuffer
    private var dustCount = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1280
    private var viewportH = 720
    private var animTime = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.05f, 0.07f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        uMVP = GLES20.glGetUniformLocation(program, "uMVP")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        uFlashPos = GLES20.glGetUniformLocation(program, "uFlashPos")
        uFlashDir = GLES20.glGetUniformLocation(program, "uFlashDir")
        uFlashOn = GLES20.glGetUniformLocation(program, "uFlashOn")
        uAmbientColor = GLES20.glGetUniformLocation(program, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uDeskFlicker = GLES20.glGetUniformLocation(program, "uDeskFlicker")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uTex = GLES20.glGetUniformLocation(program, "uTex")

        atlas = TextureAtlas(context)
        buildWorldGeometry()
        buildHandAndPropGeometry()
        buildDustMotes()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 66f, aspect, 0.08f, 34f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val state = renderStateRef.get()
        animTime += 0.016f

        // Compute day/night cold color temperature
        val dayPhase = state.dayProgress // 0=midnight, 0.25=dawn, 0.5=noon, 0.75=dusk
        val sunFactor = ((sin((dayPhase - 0.25f) * Math.PI.toFloat() * 2f) + 1f) * 0.5f).coerceIn(0f, 1f)
        val ambR = 0.14f + sunFactor * 0.22f
        val ambG = 0.19f + sunFactor * 0.25f
        val ambB = 0.26f + sunFactor * 0.22f

        val fogR = 0.03f + sunFactor * 0.16f
        val fogG = 0.05f + sunFactor * 0.20f
        val fogB = 0.08f + sunFactor * 0.24f

        GLES20.glViewport(0, 0, viewportW, viewportH)
        GLES20.glClearColor(fogR, fogG, fogB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)

        // Subtle head bobbing while walking/sprinting
        val bobAmp = when {
            state.isHiding -> 0.008f
            state.isSprinting -> 0.058f
            state.moveAmount > 0.05f -> 0.028f
            else -> 0.006f
        }
        val bobY = sin(state.moveBobPhase) * bobAmp
        val bobX = cos(state.moveBobPhase * 0.5f) * bobAmp * 0.55f

        val eyeX = state.playerX + bobX * cos(state.yaw)
        val eyeY = state.playerY + bobY
        val eyeZ = state.playerZ + bobX * sin(state.yaw)

        val dirX = (sin(state.yaw) * cos(state.pitch))
        val dirY = sin(state.pitch)
        val dirZ = (-cos(state.yaw) * cos(state.pitch))

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            eyeX + dirX, eyeY + dirY, eyeZ + dirZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uFlashPos, eyeX, eyeY - 0.08f, eyeZ)
        GLES20.glUniform3f(uFlashDir, dirX, dirY, dirZ)
        val flashActive = if (state.hasFlashlight && state.flashlightOn && !state.isHiding) 1.0f else 0.0f
        GLES20.glUniform1f(uFlashOn, flashActive)
        GLES20.glUniform3f(uAmbientColor, ambR, ambG, ambB)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        val qualityFog = state.quality.fogDensity
        GLES20.glUniform1f(uFogDensity, qualityFog)
        val flicker = if (state.quality == GraphicsQuality.LOW) 0.94f else state.flickerIntensity
        GLES20.glUniform1f(uDeskFlicker, flicker)
        GLES20.glUniform1f(uTime, animTime)

        // Draw static world
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        for (mesh in staticMeshes) {
            drawMesh(mesh, modelMatrix, mvpMatrix)
        }

        // Draw dynamic windows (intact / broken / boarded up)
        for (i in 0 until 3) {
            val isBroken = state.windowsBroken.getOrElse(i) { false }
            val isBoarded = state.windowsBoarded.getOrElse(i) { false }
            if (!isBroken) {
                drawMesh(windowGlassMeshes[i], modelMatrix, mvpMatrix)
            } else {
                drawMesh(windowBrokenMeshes[i], modelMatrix, mvpMatrix)
            }
            if (isBoarded) {
                drawMesh(windowBoardMeshes[i], modelMatrix, mvpMatrix)
            }
        }

        // Dynamic pickups in room
        if (!state.hasFlashlight) {
            drawMesh(flashlightPropMesh, modelMatrix, mvpMatrix)
        }
        if (!state.hasHammer) {
            drawMesh(hammerPropMesh, modelMatrix, mvpMatrix)
        }
        drawMesh(plankStackMesh, modelMatrix, mvpMatrix)

        // Eerie intruder silhouette outside or approaching window
        if (state.intruderActive) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.intruderPosX, state.intruderPosY, state.intruderPosZ)
            Matrix.translateM(modelMatrix, 0, 0f, sin(animTime * 2.2f) * 0.04f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            drawMesh(intruderMesh, modelMatrix, mvpMatrix)
        }

        // Subtle floating dust particles on Medium/High
        if (state.quality.dustEnabled && dustCount > 0) {
            GLES20.glUniform1f(uEmissive, 0.7f)
            GLES20.glUniform4f(uColor, 0.65f, 0.85f, 0.90f, 0.35f)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlas.white)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, sin(animTime * 0.35f) * 0.12f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            dustBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 12, dustBuffer)
            GLES20.glDisableVertexAttribArray(aNorm)
            GLES20.glDisableVertexAttribArray(aUv)
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, dustCount)
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glEnableVertexAttribArray(aUv)
        }

        // Draw articulated First-Person Hands in camera space (clear depth so hands never clip walls)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        drawFirstPersonHands(state, eyeX, eyeY, eyeZ)
    }

    private fun drawFirstPersonHands(state: WorldRenderState, camX: Float, camY: Float, camZ: Float) {
        val swayX = sin(state.moveBobPhase * 0.5f) * (if (state.moveAmount > 0.05f) 0.018f else 0.004f)
        val swayY = cos(state.moveBobPhase) * (if (state.moveAmount > 0.05f) 0.022f else 0.005f)
        val actionKick = sin(state.handActionPulse * Math.PI.toFloat()) * 0.16f

        val viewIdentity = FloatArray(16)
        Matrix.setIdentityM(viewIdentity, 0)
        val handVp = FloatArray(16)
        Matrix.multiplyMM(handVp, 0, projMatrix, 0, viewIdentity, 0)

        GLES20.glUniform3f(uCamPos, 0f, 0f, 0f)
        GLES20.glUniform3f(uFlashPos, 0f, -0.05f, 0f)
        GLES20.glUniform3f(uFlashDir, 0f, 0f, -1f)

        // Left hand
        Matrix.setIdentityM(modelMatrix, 0)
        if (state.isHiding) {
            // Covering mouth/face defensively under desk!
            Matrix.translateM(modelMatrix, 0, -0.14f + swayX * 0.3f, -0.18f + swayY * 0.2f, -0.34f)
            Matrix.rotateM(modelMatrix, 0, 28f, 0f, 0f, -1f)
            Matrix.rotateM(modelMatrix, 0, 32f, 1f, 0f, 0f)
        } else {
            Matrix.translateM(modelMatrix, 0, -0.27f - swayX, -0.26f + swayY, -0.44f)
            Matrix.rotateM(modelMatrix, 0, -14f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 18f, 1f, 0f, 0f)
        }
        Matrix.multiplyMM(mvpMatrix, 0, handVp, 0, modelMatrix, 0)
        drawMesh(leftHandMesh, modelMatrix, mvpMatrix)

        // Right hand
        Matrix.setIdentityM(modelMatrix, 0)
        if (state.isHiding) {
            Matrix.translateM(modelMatrix, 0, 0.14f - swayX * 0.3f, -0.18f - swayY * 0.2f, -0.34f)
            Matrix.rotateM(modelMatrix, 0, -28f, 0f, 0f, -1f)
            Matrix.rotateM(modelMatrix, 0, 32f, 1f, 0f, 0f)
        } else {
            val itemLift = if (state.heldItem != HeldItem.NONE) 0.05f else 0f
            Matrix.translateM(
                modelMatrix, 0,
                0.26f + swayX,
                -0.25f + swayY + itemLift - actionKick * 0.3f,
                -0.43f - actionKick * 0.4f
            )
            Matrix.rotateM(modelMatrix, 0, 12f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 16f - actionKick * 55f, 1f, 0f, 0f)
        }
        Matrix.multiplyMM(mvpMatrix, 0, handVp, 0, modelMatrix, 0)
        drawMesh(rightHandMesh, modelMatrix, mvpMatrix)

        // Draw active held item attached to right hand transform
        if (!state.isHiding) {
            when (state.heldItem) {
                HeldItem.FLASHLIGHT -> drawMesh(heldFlashlightMesh, modelMatrix, mvpMatrix)
                HeldItem.HAMMER -> drawMesh(heldHammerMesh, modelMatrix, mvpMatrix)
                HeldItem.WOOD_PLANK -> drawMesh(heldPlankMesh, modelMatrix, mvpMatrix)
                HeldItem.MICROPHONE -> drawMesh(heldMicMesh, modelMatrix, mvpMatrix)
                HeldItem.FOOD -> drawMesh(heldFoodMesh, modelMatrix, mvpMatrix)
                HeldItem.WATER -> drawMesh(heldWaterMesh, modelMatrix, mvpMatrix)
                HeldItem.NONE -> Unit
            }
        }
    }

    private fun drawMesh(mesh: GpuMesh, model: FloatArray, mvp: FloatArray) {
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0)
        GLES20.glUniform4f(uColor, mesh.r, mesh.g, mesh.b, 1.0f)
        GLES20.glUniform1f(uEmissive, mesh.emissive)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mesh.textureId)
        GLES20.glUniform1i(uTex, 0)

        val stride = 8 * 4
        mesh.vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, mesh.vertexBuffer)

        mesh.vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, mesh.vertexBuffer)

        mesh.vertexBuffer.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, mesh.vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun buildWorldGeometry() {
        staticMeshes.clear()
        val upperY = HouseMap.UPPER_Y

        // ===== BASEMENT SHELL =====
        val concrete = MeshAccumulator()
        // Floor
        concrete.addBox(0f, -0.05f, -0.1f, 8.6f, 0.1f, 8.4f, 0.55f)
        // North wall (behind desk)
        concrete.addBox(0f, 1.35f, -4.2f, 8.6f, 2.8f, 0.2f, 0.4f)
        // South wall
        concrete.addBox(0f, 1.35f, 3.9f, 8.6f, 2.8f, 0.2f, 0.4f)
        // West wall
        concrete.addBox(-4.2f, 1.35f, -0.1f, 0.2f, 2.8f, 8.4f, 0.4f)
        // East wall
        concrete.addBox(4.25f, 1.35f, -0.1f, 0.2f, 2.8f, 8.4f, 0.4f)
        // Basement ceiling (partial leaving stairwell opening x in [2.45,4.25], z in [-0.2,3.4])
        concrete.addBox(-0.85f, 2.65f, -0.15f, 6.7f, 0.12f, 8.3f, 0.45f)
        concrete.addBox(3.35f, 2.65f, -2.2f, 1.8f, 0.12f, 4.1f, 0.45f)
        // Support pillars
        concrete.addBox(-2.8f, 1.3f, 1.2f, 0.28f, 2.6f, 0.28f, 0.5f)
        concrete.addBox(2.35f, 1.3f, -2.2f, 0.24f, 2.6f, 0.24f, 0.5f)
        staticMeshes.add(concrete.toGpuMesh(atlas.concrete, 0.72f, 0.78f, 0.85f))

        // Ceiling pipes & conduit in basement
        val pipes = MeshAccumulator()
        pipes.addCylinder(0f, 2.42f, -3.55f, 0.055f, 8.2f, 8, 'X')
        pipes.addCylinder(-3.65f, 2.42f, 0f, 0.045f, 7.8f, 8, 'Z')
        pipes.addBox(1.8f, 1.45f, -4.05f, 0.55f, 0.68f, 0.12f) // Electrical breaker box
        // Stair handrail
        pipes.addBox(2.5f, 1.65f, 1.55f, 0.06f, 0.06f, 3.6f)
        pipes.addBox(2.5f, 0.95f, 0.0f, 0.06f, 1.4f, 0.06f)
        pipes.addBox(2.5f, 2.35f, 3.2f, 0.06f, 1.4f, 0.06f)
        staticMeshes.add(pipes.toGpuMesh(atlas.metal, 0.58f, 0.66f, 0.74f))

        // Basement hanging cold bulb
        val lamp = MeshAccumulator()
        lamp.addBox(0f, 2.38f, -1.8f, 0.04f, 0.5f, 0.04f)
        lamp.addCylinder(0f, 2.08f, -1.8f, 0.19f, 0.14f, 10, 'Y')
        // Hallway ceiling fixture
        lamp.addBox(0.5f, upperY + 2.55f, 1.5f, 0.35f, 0.12f, 0.35f)
        staticMeshes.add(lamp.toGpuMesh(atlas.metal, 0.95f, 0.92f, 0.80f, emissive = 0.85f))

        // ===== BASEMENT RADIO DESK & DETAILED PROPS =====
        val deskWood = MeshAccumulator()
        // Tabletop
        deskWood.addBox(0f, 0.82f, -2.55f, 2.55f, 0.07f, 0.95f)
        // Left & right thick side panels (creating cozy hiding cavity underneath!)
        deskWood.addBox(-1.22f, 0.41f, -2.55f, 0.08f, 0.82f, 0.90f)
        deskWood.addBox(1.22f, 0.41f, -2.55f, 0.08f, 0.82f, 0.90f)
        deskWood.addBox(0f, 0.32f, -2.96f, 2.45f, 0.64f, 0.05f) // Back modesty panel
        // Shelves left & right
        deskWood.addBox(-3.72f, 0.05f, -2.4f, 0.75f, 0.06f, 1.8f)
        deskWood.addBox(-3.72f, 0.75f, -2.4f, 0.75f, 0.06f, 1.8f)
        deskWood.addBox(-3.72f, 1.45f, -2.4f, 0.75f, 0.06f, 1.8f)
        deskWood.addBox(3.7f, 0.75f, -2.7f, 0.78f, 0.06f, 1.6f)
        deskWood.addBox(3.7f, 1.45f, -2.7f, 0.78f, 0.06f, 1.6f)
        // Wooden chair behind desk
        deskWood.addBox(0f, 0.46f, -1.1f, 0.50f, 0.06f, 0.50f)
        deskWood.addBox(0f, 0.78f, -0.87f, 0.48f, 0.58f, 0.06f)
        deskWood.addBox(-0.2f, 0.23f, -1.3f, 0.05f, 0.46f, 0.05f)
        deskWood.addBox(0.2f, 0.23f, -1.3f, 0.05f, 0.46f, 0.05f)
        deskWood.addBox(-0.2f, 0.23f, -0.9f, 0.05f, 0.46f, 0.05f)
        deskWood.addBox(0.2f, 0.23f, -0.9f, 0.05f, 0.46f, 0.05f)
        // Family picture frame border
        deskWood.addBox(-1.05f, 1.00f, -2.68f, 0.24f, 0.30f, 0.03f)
        // Stairs treads climbing from basement to upper floor
        val steps = 12
        for (i in 0 until steps) {
            val t = i.toFloat() / steps
            val sy = t * upperY + 0.1f
            val sz = -0.15f + t * 3.35f
            deskWood.addBox(3.32f, sy, sz, 1.45f, 0.18f, 0.30f)
        }
        staticMeshes.add(deskWood.toGpuMesh(atlas.darkWood, 0.85f, 0.78f, 0.72f))

        // Basement rug
        val rug = MeshAccumulator()
        rug.addBox(0f, 0.01f, -1.3f, 2.8f, 0.02f, 2.2f)
        // Living room rug
        rug.addBox(-2.1f, upperY + 0.01f, -1.1f, 3.2f, 0.02f, 2.5f)
        // Hallway runner rug
        rug.addBox(0.2f, upperY + 0.01f, 2.2f, 3.6f, 0.02f, 1.1f)
        staticMeshes.add(rug.toGpuMesh(atlas.fabric, 0.46f, 0.56f, 0.66f))

        // Wall Map pinned on basement North-West wall (custom generated drawable!)
        val mapMesh = MeshAccumulator()
        mapMesh.addQuad(
            -3.05f, 1.12f, -4.08f, 0f, 1f,
            -1.65f, 1.12f, -4.08f, 1f, 1f,
            -1.65f, 2.18f, -4.08f, 1f, 0f,
            -3.05f, 2.18f, -4.08f, 0f, 0f,
            0f, 0f, 1f
        )
        staticMeshes.add(mapMesh.toGpuMesh(atlas.wallMap, 0.92f, 0.95f, 0.95f, emissive = 0.06f))

        // Detailed Family Photo on desk (custom generated drawable!)
        val photoMesh = MeshAccumulator()
        photoMesh.addQuad(
            -1.15f, 0.88f, -2.65f, 0f, 1f,
            -0.95f, 0.88f, -2.65f, 1f, 1f,
            -0.95f, 1.13f, -2.65f, 1f, 0f,
            -1.15f, 1.13f, -2.65f, 0f, 0f,
            0f, 0f, 1f
        )
        staticMeshes.add(photoMesh.toGpuMesh(atlas.familyPhoto, 0.96f, 0.96f, 0.96f, emissive = 0.08f))

        // Old CRT PC chassis + glowing monitor screen
        val pcCase = MeshAccumulator()
        pcCase.addBox(-0.15f, 1.07f, -2.78f, 0.44f, 0.40f, 0.36f) // CRT body
        pcCase.addBox(-0.15f, 0.88f, -2.75f, 0.36f, 0.06f, 0.30f) // Stand
        pcCase.addBox(-0.15f, 0.87f, -2.42f, 0.38f, 0.025f, 0.14f) // Keyboard
        // Boom microphone & arm
        pcCase.addBox(0.88f, 1.12f, -2.62f, 0.03f, 0.56f, 0.03f)
        pcCase.addBox(0.62f, 1.32f, -2.42f, 0.52f, 0.03f, 0.03f)
        pcCase.addCylinder(0.36f, 1.28f, -2.28f, 0.045f, 0.16f, 10, 'Z')
        // Mixer board
        pcCase.addBox(0.38f, 0.88f, -2.38f, 0.36f, 0.05f, 0.24f)
        // Old cell phone
        pcCase.addBox(0.95f, 0.87f, -2.26f, 0.07f, 0.028f, 0.14f)
        pcCase.addBox(0.95f, 0.95f, -2.31f, 0.012f, 0.06f, 0.012f) // Antenna
        // Security tablet stand
        pcCase.addBox(-0.74f, 0.93f, -2.35f, 0.28f, 0.18f, 0.022f)
        // Desk clock
        pcCase.addBox(0.08f, 0.90f, -2.60f, 0.12f, 0.07f, 0.06f)
        // Shelves cardboard boxes
        pcCase.addBox(-3.72f, 0.24f, -2.1f, 0.42f, 0.32f, 0.42f)
        pcCase.addBox(-3.72f, 0.94f, -2.6f, 0.45f, 0.34f, 0.45f)
        pcCase.addBox(3.7f, 0.92f, -2.8f, 0.48f, 0.30f, 0.42f)
        staticMeshes.add(pcCase.toGpuMesh(atlas.metal, 0.62f, 0.68f, 0.74f))

        // Glowing CRT screen
        val crtMesh = MeshAccumulator()
        crtMesh.addQuad(
            -0.33f, 0.92f, -2.59f, 0f, 1f,
            0.03f, 0.92f, -2.59f, 1f, 1f,
            0.03f, 1.21f, -2.59f, 1f, 0f,
            -0.33f, 1.21f, -2.59f, 0f, 0f,
            0f, 0f, 1f
        )
        // Security tablet screen glow
        crtMesh.addQuad(
            -0.86f, 0.86f, -2.335f, 0f, 1f,
            -0.62f, 0.86f, -2.335f, 1f, 1f,
            -0.62f, 1.00f, -2.335f, 1f, 0f,
            -0.86f, 1.00f, -2.335f, 0f, 0f,
            0f, 0f, 1f
        )
        staticMeshes.add(crtMesh.toGpuMesh(atlas.crtScreen, 0.72f, 1.0f, 0.96f, emissive = 0.92f))

        // Radio transceiver box + front face dial (99.0)
        val radioBox = MeshAccumulator()
        radioBox.addBox(0.55f, 1.01f, -2.68f, 0.44f, 0.28f, 0.30f)
        staticMeshes.add(radioBox.toGpuMesh(atlas.metal, 0.32f, 0.38f, 0.44f))
        val radioFaceMesh = MeshAccumulator()
        radioFaceMesh.addQuad(
            0.35f, 0.90f, -2.525f, 0f, 1f,
            0.75f, 0.90f, -2.525f, 1f, 1f,
            0.75f, 1.13f, -2.525f, 1f, 0f,
            0.35f, 1.13f, -2.525f, 0f, 0f,
            0f, 0f, 1f
        )
        staticMeshes.add(radioFaceMesh.toGpuMesh(atlas.radioFace, 1.0f, 0.95f, 0.9f, emissive = 0.75f))

        // Notebooks, pens, pencils on desk
        val deskPaper = MeshAccumulator()
        deskPaper.addBox(-0.46f, 0.865f, -2.26f, 0.22f, 0.015f, 0.28f) // Notebook 1
        deskPaper.addBox(-0.22f, 0.865f, -2.18f, 0.17f, 0.012f, 0.22f) // Notebook 2
        deskPaper.addBox(-0.62f, 0.87f, -2.22f, 0.014f, 0.012f, 0.16f) // Pencil
        deskPaper.addBox(-0.56f, 0.87f, -2.24f, 0.014f, 0.012f, 0.16f) // Pen
        staticMeshes.add(deskPaper.toGpuMesh(atlas.white, 0.82f, 0.85f, 0.80f))

        // ===== UPPER FLOOR SHELL =====
        val upperWoodFloor = MeshAccumulator()
        // Living & Kitchen floor (leaving stair cutout x in [2.45,4.25], z in [-0.2,3.1])
        upperWoodFloor.addBox(-0.95f, upperY - 0.05f, -0.2f, 6.85f, 0.10f, 8.2f, 0.5f)
        upperWoodFloor.addBox(3.35f, upperY - 0.05f, -2.25f, 1.95f, 0.10f, 4.1f, 0.5f)
        upperWoodFloor.addBox(3.35f, upperY - 0.05f, 3.45f, 1.95f, 0.10f, 0.9f, 0.5f)
        staticMeshes.add(upperWoodFloor.toGpuMesh(atlas.woodFloor, 0.78f, 0.72f, 0.68f))

        // Kitchen tiled floor overlay
        val kTile = MeshAccumulator()
        kTile.addBox(2.7f, upperY + 0.008f, -2.2f, 3.4f, 0.015f, 3.9f, 0.6f)
        staticMeshes.add(kTile.toGpuMesh(atlas.kitchenTile, 0.82f, 0.86f, 0.90f))

        // Upper walls (plaster)
        val upperWalls = MeshAccumulator()
        // North wall
        upperWalls.addBox(0f, upperY + 1.35f, -4.25f, 9.0f, 2.75f, 0.18f, 0.4f)
        // South wall (front door wall)
        upperWalls.addBox(0f, upperY + 1.35f, 3.82f, 9.0f, 2.75f, 0.18f, 0.4f)
        // West wall
        upperWalls.addBox(-4.45f, upperY + 1.35f, -0.2f, 0.18f, 2.75f, 8.2f, 0.4f)
        // East wall
        upperWalls.addBox(4.35f, upperY + 1.35f, -0.2f, 0.18f, 2.75f, 8.2f, 0.4f)
        // Ceiling
        upperWalls.addBox(0f, upperY + 2.72f, -0.2f, 9.0f, 0.12f, 8.2f, 0.45f)
        // Kitchen / Living room divider partial wall
        upperWalls.addBox(1.0f, upperY + 1.35f, -2.9f, 0.16f, 2.7f, 2.6f, 0.4f)
        staticMeshes.add(upperWalls.toGpuMesh(atlas.plasterWall, 0.72f, 0.78f, 0.86f))

        // Locked front door (Hallway South)
        val door = MeshAccumulator()
        door.addBox(-0.4f, upperY + 1.05f, 3.70f, 1.05f, 2.1f, 0.08f)
        staticMeshes.add(door.toGpuMesh(atlas.darkWood, 0.56f, 0.46f, 0.40f))

        // Living Room Furniture (decorated!)
        val livingSofa = MeshAccumulator()
        livingSofa.addBox(-2.1f, upperY + 0.30f, 0.45f, 2.2f, 0.48f, 0.78f)
        livingSofa.addBox(-2.1f, upperY + 0.68f, 0.78f, 2.2f, 0.55f, 0.22f)
        livingSofa.addBox(-3.12f, upperY + 0.48f, 0.45f, 0.22f, 0.52f, 0.78f)
        livingSofa.addBox(-1.08f, upperY + 0.48f, 0.45f, 0.22f, 0.52f, 0.78f)
        staticMeshes.add(livingSofa.toGpuMesh(atlas.fabric, 0.40f, 0.50f, 0.62f))

        val livingWood = MeshAccumulator()
        // Coffee table
        livingWood.addBox(-1.65f, upperY + 0.44f, -0.88f, 1.15f, 0.06f, 0.65f)
        livingWood.addBox(-2.1f, upperY + 0.22f, -0.64f, 0.06f, 0.44f, 0.06f)
        livingWood.addBox(-1.2f, upperY + 0.22f, -0.64f, 0.06f, 0.44f, 0.06f)
        livingWood.addBox(-2.1f, upperY + 0.22f, -1.12f, 0.06f, 0.44f, 0.06f)
        livingWood.addBox(-1.2f, upperY + 0.22f, -1.12f, 0.06f, 0.44f, 0.06f)
        // TV stand & old television
        livingWood.addBox(-3.82f, upperY + 0.36f, -2.95f, 0.56f, 0.68f, 1.15f)
        livingWood.addBox(-3.85f, upperY + 0.96f, -2.95f, 0.42f, 0.54f, 0.72f)
        // Coat rack in hallway
        livingWood.addBox(-3.65f, upperY + 0.95f, 3.25f, 0.08f, 1.85f, 0.08f)
        // Kitchen dining table
        livingWood.addBox(2.65f, upperY + 0.74f, -1.88f, 1.12f, 0.06f, 0.78f)
        livingWood.addBox(2.2f, upperY + 0.37f, -1.58f, 0.06f, 0.74f, 0.06f)
        livingWood.addBox(3.1f, upperY + 0.37f, -1.58f, 0.06f, 0.74f, 0.06f)
        livingWood.addBox(2.2f, upperY + 0.37f, -2.18f, 0.06f, 0.74f, 0.06f)
        livingWood.addBox(3.1f, upperY + 0.37f, -2.18f, 0.06f, 0.74f, 0.06f)
        staticMeshes.add(livingWood.toGpuMesh(atlas.darkWood, 0.78f, 0.68f, 0.60f))

        // Kitchen cabinets, counters, fridge, sink, food & water supplies!
        val kitchen = MeshAccumulator()
        kitchen.addBox(2.75f, upperY + 0.45f, -3.65f, 2.95f, 0.88f, 0.78f) // Counter base
        kitchen.addBox(2.75f, upperY + 1.98f, -3.95f, 2.95f, 0.75f, 0.38f) // Upper cabinets
        kitchen.addBox(3.92f, upperY + 1.02f, -2.05f, 0.78f, 1.98f, 0.80f) // Fridge
        staticMeshes.add(kitchen.toGpuMesh(atlas.metal, 0.78f, 0.82f, 0.86f))

        // Food cans & water bottle visual indicators in kitchen
        val foodMesh = MeshAccumulator()
        foodMesh.addCylinder(3.45f, upperY + 0.99f, -3.55f, 0.07f, 0.16f, 8, 'Y')
        foodMesh.addCylinder(3.62f, upperY + 0.98f, -3.48f, 0.06f, 0.14f, 8, 'Y')
        staticMeshes.add(foodMesh.toGpuMesh(atlas.white, 0.92f, 0.56f, 0.24f, emissive = 0.14f))

        val waterMesh = MeshAccumulator()
        waterMesh.addCylinder(2.85f, upperY + 0.92f, -1.85f, 0.06f, 0.28f, 8, 'Y')
        waterMesh.addCylinder(2.68f, upperY + 0.90f, -1.82f, 0.05f, 0.24f, 8, 'Y')
        staticMeshes.add(waterMesh.toGpuMesh(atlas.white, 0.38f, 0.78f, 0.96f, emissive = 0.18f))

        // ===== 3 BREAKABLE & BOARDABLE WINDOWS =====
        windowGlassMeshes.clear()
        windowBrokenMeshes.clear()
        windowBoardMeshes.clear()
        val windowCoords = listOf(
            floatArrayOf(-2.8f, upperY + 1.45f, -4.14f, 1.15f, 1.10f, 0.04f, 0f), // North-West
            floatArrayOf(-0.6f, upperY + 1.45f, -4.14f, 1.15f, 1.10f, 0.04f, 0f), // North-Center
            floatArrayOf(-4.34f, upperY + 1.45f, -1.6f, 0.04f, 1.10f, 1.15f, 1f)  // West
        )
        for (w in windowCoords) {
            val g = MeshAccumulator()
            g.addBox(w[0], w[1], w[2], w[3], w[4], w[5])
            windowGlassMeshes.add(g.toGpuMesh(atlas.windowGlass, 0.65f, 0.80f, 0.96f, emissive = 0.25f))

            val br = MeshAccumulator()
            // Jagged dark shattered frame
            br.addBox(w[0], w[1], w[2], w[3], w[4], w[5])
            windowBrokenMeshes.add(br.toGpuMesh(atlas.metal, 0.10f, 0.12f, 0.16f, emissive = 0.02f))

            val bd = MeshAccumulator()
            if (w[6] < 0.5f) {
                bd.addBox(w[0], w[1] + 0.30f, w[2] + 0.08f, 1.38f, 0.20f, 0.06f)
                bd.addBox(w[0], w[1] - 0.02f, w[2] + 0.08f, 1.38f, 0.20f, 0.06f)
                bd.addBox(w[0], w[1] - 0.34f, w[2] + 0.08f, 1.38f, 0.20f, 0.06f)
            } else {
                bd.addBox(w[0] + 0.08f, w[1] + 0.30f, w[2], 0.06f, 0.20f, 1.38f)
                bd.addBox(w[0] + 0.08f, w[1] - 0.02f, w[2], 0.06f, 0.20f, 1.38f)
                bd.addBox(w[0] + 0.08f, w[1] - 0.34f, w[2], 0.06f, 0.20f, 1.38f)
            }
            windowBoardMeshes.add(bd.toGpuMesh(atlas.darkWood, 0.82f, 0.68f, 0.48f))
        }

        // Dynamic pickups
        val fl = MeshAccumulator()
        fl.addCylinder(2.2f, upperY + 0.94f, -3.55f, 0.045f, 0.26f, 8, 'Z')
        flashlightPropMesh = fl.toGpuMesh(atlas.white, 0.96f, 0.82f, 0.26f, emissive = 0.26f)

        val hm = MeshAccumulator()
        hm.addBox(-1.6f, upperY + 0.50f, -0.88f, 0.05f, 0.04f, 0.34f)
        hm.addBox(-1.6f, upperY + 0.52f, -1.03f, 0.16f, 0.06f, 0.06f)
        hammerPropMesh = hm.toGpuMesh(atlas.metal, 0.90f, 0.60f, 0.32f, emissive = 0.16f)

        val pl = MeshAccumulator()
        pl.addBox(-3.55f, upperY + 0.08f, 0.35f, 0.28f, 0.06f, 1.25f)
        pl.addBox(-3.52f, upperY + 0.15f, 0.35f, 0.28f, 0.06f, 1.25f)
        pl.addBox(-3.58f, upperY + 0.22f, 0.35f, 0.28f, 0.06f, 1.25f)
        plankStackMesh = pl.toGpuMesh(atlas.darkWood, 0.88f, 0.72f, 0.52f, emissive = 0.10f)

        // Eerie tall dark intruder silhouette
        val intr = MeshAccumulator()
        intr.addBox(0f, 0.95f, 0f, 0.48f, 1.25f, 0.28f)
        intr.addCylinder(0f, 1.76f, 0f, 0.16f, 0.30f, 10, 'Y')
        intr.addBox(-0.14f, 0.30f, 0f, 0.16f, 0.65f, 0.18f)
        intr.addBox(0.14f, 0.30f, 0f, 0.16f, 0.65f, 0.18f)
        intruderMesh = intr.toGpuMesh(atlas.white, 0.05f, 0.06f, 0.09f)
    }

    private fun buildHandAndPropGeometry() {
        // Detailed sculpted forearm + palm + articulated fingers (left)
        val lh = MeshAccumulator()
        lh.addBox(0f, -0.05f, 0.14f, 0.075f, 0.065f, 0.22f) // Forearm sleeve/wrist
        lh.addBox(0f, 0f, 0f, 0.088f, 0.036f, 0.095f)        // Palm
        for (i in 0 until 4) {
            val fx = -0.032f + i * 0.021f
            lh.addBox(fx, 0.008f, -0.068f, 0.016f, 0.018f, 0.056f) // Fingers
        }
        lh.addBox(0.050f, 0.004f, -0.020f, 0.018f, 0.020f, 0.044f) // Thumb
        leftHandMesh = lh.toGpuMesh(atlas.white, 0.72f, 0.58f, 0.52f)

        val rh = MeshAccumulator()
        rh.addBox(0f, -0.05f, 0.14f, 0.075f, 0.065f, 0.22f)
        rh.addBox(0f, 0f, 0f, 0.088f, 0.036f, 0.095f)
        for (i in 0 until 4) {
            val fx = -0.032f + i * 0.021f
            rh.addBox(fx, 0.008f, -0.068f, 0.016f, 0.018f, 0.056f)
        }
        rh.addBox(-0.050f, 0.004f, -0.020f, 0.018f, 0.020f, 0.044f)
        rightHandMesh = rh.toGpuMesh(atlas.white, 0.72f, 0.58f, 0.52f)

        // Held flashlight
        val hf = MeshAccumulator()
        hf.addCylinder(0f, 0.03f, -0.06f, 0.028f, 0.18f, 10, 'Z')
        hf.addCylinder(0f, 0.03f, -0.15f, 0.040f, 0.04f, 10, 'Z')
        heldFlashlightMesh = hf.toGpuMesh(atlas.metal, 0.26f, 0.30f, 0.36f, emissive = 0.25f)

        // Held hammer
        val hh = MeshAccumulator()
        hh.addBox(0f, 0.09f, -0.04f, 0.028f, 0.22f, 0.032f)
        hh.addBox(0f, 0.20f, -0.07f, 0.045f, 0.048f, 0.14f)
        heldHammerMesh = hh.toGpuMesh(atlas.darkWood, 0.62f, 0.48f, 0.38f)

        // Held wooden plank
        val hp = MeshAccumulator()
        hp.addBox(-0.06f, 0.04f, -0.12f, 0.36f, 0.045f, 0.14f)
        heldPlankMesh = hp.toGpuMesh(atlas.darkWood, 0.80f, 0.64f, 0.46f)

        // Held mic
        val hm = MeshAccumulator()
        hm.addCylinder(0f, 0.07f, -0.04f, 0.022f, 0.16f, 8, 'Y')
        hm.addCylinder(0f, 0.16f, -0.04f, 0.038f, 0.05f, 8, 'Y')
        heldMicMesh = hm.toGpuMesh(atlas.metal, 0.25f, 0.30f, 0.35f)

        // Held food can
        val hfd = MeshAccumulator()
        hfd.addCylinder(0f, 0.05f, -0.04f, 0.045f, 0.10f, 8, 'Y')
        heldFoodMesh = hfd.toGpuMesh(atlas.white, 0.90f, 0.54f, 0.22f)

        // Held water bottle
        val hw = MeshAccumulator()
        hw.addCylinder(0f, 0.07f, -0.04f, 0.038f, 0.17f, 8, 'Y')
        heldWaterMesh = hw.toGpuMesh(atlas.white, 0.38f, 0.78f, 0.96f, emissive = 0.20f)
    }

    private fun buildDustMotes() {
        val count = 90
        val arr = FloatArray(count * 3)
        for (i in 0 until count) {
            arr[i * 3] = ((i * 37 % 100) / 100f - 0.5f) * 7.6f
            arr[i * 3 + 1] = 0.4f + ((i * 53 % 100) / 100f) * 4.5f
            arr[i * 3 + 2] = ((i * 71 % 100) / 100f - 0.5f) * 7.6f
        }
        val bb = ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder())
        dustBuffer = bb.asFloatBuffer().put(arr)
        dustBuffer.position(0)
        dustCount = count
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vShader)
        GLES20.glAttachShader(p, fShader)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModel) * aNorm);
                vUv = aUv;
                gl_Position = uMVP * vec4(aPos, 1.0);
                gl_PointSize = 3.0;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec4 uColor;
            uniform float uEmissive;
            uniform vec3 uCamPos;
            uniform vec3 uFlashPos;
            uniform vec3 uFlashDir;
            uniform float uFlashOn;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uDeskFlicker;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 tex = texture2D(uTex, vUv) * uColor;
                vec3 norm = normalize(vNormal);

                // Cold atmospheric ambient + subtle top fill
                vec3 lighting = uAmbientColor * (0.72 + 0.28 * max(norm.y, 0.0));

                // Basement booth hanging cold-tungsten lamp (0, 2.05, -1.8)
                vec3 lDesk = vec3(0.0, 2.05, -1.8) - vWorldPos;
                float dDesk = length(lDesk);
                float attDesk = 1.0 / (1.0 + 0.16 * dDesk * dDesk);
                float diffDesk = max(dot(norm, normalize(lDesk)), 0.0);
                lighting += vec3(0.55, 0.80, 0.90) * diffDesk * attDesk * 1.15 * uDeskFlicker;

                // CRT cyan spill on desk
                vec3 lCrt = vec3(-0.15, 1.08, -2.50) - vWorldPos;
                float dCrt = length(lCrt);
                float attCrt = 1.0 / (1.0 + 1.4 * dCrt * dCrt);
                lighting += vec3(0.28, 0.90, 0.82) * attCrt * 0.85;

                // Upper floor dim cold ceiling lamp
                vec3 lUp = vec3(0.2, 5.15, -0.5) - vWorldPos;
                float dUp = length(lUp);
                float attUp = 1.0 / (1.0 + 0.18 * dUp * dUp);
                lighting += vec3(0.56, 0.68, 0.84) * max(dot(norm, normalize(lUp)), 0.0) * attUp * 0.95;

                // Realistic attenuated flashlight spotlight cone
                if (uFlashOn > 0.5) {
                    vec3 toFrag = vWorldPos - uFlashPos;
                    float dist = length(toFrag);
                    vec3 dir = normalize(toFrag);
                    float spot = dot(dir, normalize(uFlashDir));
                    float cone = smoothstep(0.76, 0.94, spot);
                    float attF = 1.0 / (1.0 + 0.12 * dist * dist);
                    float diffF = max(dot(norm, -dir), 0.0);
                    lighting += vec3(0.95, 0.96, 0.88) * cone * attF * (0.45 + 0.55 * diffF) * 1.65;
                }

                vec3 litColor = mix(tex.rgb * lighting, tex.rgb * 1.25, uEmissive);

                // Cold psychological horror distance fog
                float camDist = length(vWorldPos - uCamPos);
                float fogAmt = 1.0 - exp(-pow(camDist * uFogDensity, 1.7));
                vec3 finalColor = mix(litColor, uFogColor, clamp(fogAmt, 0.0, 0.92));

                gl_FragColor = vec4(finalColor, 1.0);
            }
        """
    }
}
