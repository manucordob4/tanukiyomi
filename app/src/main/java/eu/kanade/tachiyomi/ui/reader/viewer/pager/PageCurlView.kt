package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.content.Context
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.core.view.isInvisible
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Tanukiyomi-specific file
 *
 * Draws the page being turned as paper curling around a cylinder, over the pager. The page is captured once per turn
 * into a GL texture, the real page is hidden while the curl stands in for it, and a soft shadow falls on the page
 * beneath along the fold.
 *
 * Everything runs on the main thread so each frame matches the pager's scroll. [curl] returns false until the curl is
 * on screen, so the caller keeps drawing the page itself until then, and for good if GL can't be set up.
 */
class PageCurlView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    private var gl: CurlGl? = null
    private var failed = false

    private var turningPage: View? = null
    private var capturedPage: View? = null
    private var capturing = false
    private var pageReady = false
    private var drawn = false
    private var shown = false
    private var progress = 0f
    private var spineOnLeft = true

    /** The turning page's paper, as fractions of its size; only it curls and casts a shadow. */
    private var paper = RectF(0f, 0f, 1f, 1f)

    init {
        isOpaque = false
        isInvisible = true
        surfaceTextureListener = this
    }

    /** Sets GL up ahead of the first turn: a texture view only gets its surface once it's drawn. */
    fun prepare() {
        if (gl == null && !failed) isInvisible = false
    }

    /**
     * Curls [page] by [progress], 0 flat to 1 turned away. Returns whether the curl is on screen in its place, so the
     * caller should hide the page.
     */
    fun curl(page: View, progress: Float, spineOnLeft: Boolean): Boolean {
        if (failed) return false
        this.progress = progress
        this.spineOnLeft = spineOnLeft
        if (page !== turningPage) {
            stop()
            turningPage = page
            paper = page.paperBounds()
                ?.takeIf { page.width > 0 && page.height > 0 }
                ?.let { RectF(it.left / page.width, it.top / page.height, it.right / page.width, it.bottom / page.height) }
                ?: RectF(0f, 0f, 1f, 1f)
            isInvisible = false
            capture()
        } else if (pageReady) {
            render()
        }
        return shown
    }

    /** Ends the turn of [page], or of any page, and shows the page again. */
    fun stop(page: View? = null) {
        val turning = turningPage ?: return
        if (page != null && page !== turning) return
        turning.alpha = 1f
        turningPage = null
        capturedPage = null
        pageReady = false
        shown = false
        // Otherwise the next turn would show this one's last frame until its own is drawn
        if (drawn) guarded { gl?.clear() }
        drawn = false
        isInvisible = true
    }

    fun release() {
        stop()
        gl?.release()
        gl = null
        capturing = false
    }

    private fun capture() {
        val gl = gl ?: return
        val page = turningPage ?: return
        if (capturing || page.width == 0 || page.height == 0) return
        capturing = true
        capturedPage = page
        guarded { gl.capture(page) }
    }

    private fun onPageCaptured() {
        val gl = gl ?: return
        guarded { gl.latchPage() }
        capturing = false
        val page = turningPage ?: return
        // The turn moved on to another page while this capture was on its way
        if (capturedPage !== page) {
            capture()
            return
        }
        pageReady = true
        render()
    }

    private fun render() {
        guarded { gl?.draw(width, height, progress, spineOnLeft, paper) }
        drawn = true
    }

    /** Runs a GL step, giving up on the curl for good if it fails. */
    private inline fun guarded(block: () -> Unit) {
        if (failed) return
        try {
            block()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Page curl failed, turning pages without it" }
            failed = true
            release()
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        guarded { gl = CurlGl(surface, ::onPageCaptured) }
        if (turningPage == null) isInvisible = true
        capture()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        release()
        return true
    }

    // Called while this view draws its new frame, so the page hides one frame after the curl shows up over it
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        if (!drawn || shown) return
        val page = turningPage ?: return
        shown = true
        page.hideForCurl()
    }
}

private class CurlGl(output: SurfaceTexture, onPageCaptured: () -> Unit) {

    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context = EGL14.EGL_NO_CONTEXT
    private var surface = EGL14.EGL_NO_SURFACE

    private var pageProgram = 0
    private var shadowProgram = 0
    private val meshBuffers = IntArray(2)
    private val pageTexture = IntArray(1)
    private var pageSurfaceTexture: SurfaceTexture? = null
    private var pageSurface: Surface? = null
    private val texMatrix = FloatArray(16)
    private val shadowVertices = floatBuffer(4 * 3)

    init {
        try {
            check(EGL14.eglInitialize(display, IntArray(1), 0, IntArray(1), 0))
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            EGL14.eglChooseConfig(display, CONFIG_ATTRIBS, 0, configs, 0, 1, count, 0)
            val config = checkNotNull(configs[0].takeIf { count[0] > 0 })
            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            check(context != EGL14.EGL_NO_CONTEXT)
            surface = EGL14.eglCreateWindowSurface(display, config, output, intArrayOf(EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE)
            makeCurrent()
            // Waiting for a free buffer would stall the main thread
            EGL14.eglSwapInterval(display, 0)

            pageProgram = program(PAGE_VERTEX_SHADER, PAGE_FRAGMENT_SHADER)
            shadowProgram = program(SHADOW_VERTEX_SHADER, SHADOW_FRAGMENT_SHADER)
            uploadMesh()

            GLES20.glGenTextures(1, pageTexture, 0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, pageTexture[0])
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            val wrap = GLES20.GL_CLAMP_TO_EDGE
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, wrap)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, wrap)
            val pageTarget = SurfaceTexture(pageTexture[0])
            pageTarget.setOnFrameAvailableListener({ onPageCaptured() }, Handler(Looper.getMainLooper()))
            pageSurfaceTexture = pageTarget
            pageSurface = Surface(pageTarget)
            checkGl()
        } catch (e: Exception) {
            release()
            throw e
        }
    }

    /**
     * Draws [page] into the page texture through a hardware canvas, which keeps hardware bitmaps and layers working
     * and never copies the page through the CPU. The frame arrives asynchronously, see [latchPage].
     */
    fun capture(page: View) {
        val target = checkNotNull(pageSurface)
        checkNotNull(pageSurfaceTexture).setDefaultBufferSize(page.width, page.height)
        val canvas = target.lockHardwareCanvas()
        // The 3D turn may have shaded the page; the curl lights it itself
        val shade = page.foreground
        val shadeAlpha = shade?.alpha ?: 0
        try {
            shade?.alpha = 0
            page.draw(canvas)
        } finally {
            shade?.alpha = shadeAlpha
            target.unlockCanvasAndPost(canvas)
        }
    }

    fun latchPage() {
        makeCurrent()
        val target = checkNotNull(pageSurfaceTexture)
        target.updateTexImage()
        target.getTransformMatrix(texMatrix)
    }

    fun clear() {
        makeCurrent()
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        EGL14.eglSwapBuffers(display, surface)
    }

    /**
     * Works in a frame where the spine is on the left; [spineOnLeft] false mirrors it. The curl's axis is tilted so
     * the bottom corner lifts first, and sweeps from beyond that corner to past the spine, where the curl has left
     * the screen.
     */
    fun draw(width: Int, height: Int, progress: Float, spineOnLeft: Boolean, paper: RectF) {
        makeCurrent()
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val w = width.toFloat()
        val h = height.toFloat()
        val radius = w * CURL_RADIUS
        val normalX = cos(CURL_TILT)
        val normalY = sin(CURL_TILT)
        val start = w * normalX + h * normalY
        val axis = start + (-radius - start) * progress
        val mirror = if (spineOnLeft) 0f else 1f

        // How far the curl reaches past its axis, short of a half turn while only the corner has lifted
        val lifted = start - axis
        val reach = if (lifted >= radius * PI.toFloat() / 2) radius else radius * sin(lifted / radius)
        val edge = axis + reach
        val shadowWidth = radius * SHADOW_WIDTH
        val length = hypot(w, h) * 2
        val fade = min(1f, lifted / radius) * (1f - progress)
        shadowVertices.clear()
        for (t in 0..1) {
            val across = edge + shadowWidth * t
            for (side in intArrayOf(-1, 1)) {
                shadowVertices.put(normalX * across - normalY * length * side)
                shadowVertices.put(normalY * across + normalX * length * side)
                shadowVertices.put(t.toFloat())
            }
        }
        shadowVertices.position(0)

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(shadowProgram)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(shadowProgram, "uSize"), w, h)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(shadowProgram, "uMirror"), mirror)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(shadowProgram, "uStrength"), SHADOW_STRENGTH * fade)
        GLES20.glUniform4f(
            GLES20.glGetUniformLocation(shadowProgram, "uPaper"),
            paper.left,
            paper.top,
            paper.right,
            paper.bottom,
        )
        val shadowPosition = GLES20.glGetAttribLocation(shadowProgram, "aPos")
        val shadowAcross = GLES20.glGetAttribLocation(shadowProgram, "aAcross")
        GLES20.glEnableVertexAttribArray(shadowPosition)
        GLES20.glEnableVertexAttribArray(shadowAcross)
        GLES20.glVertexAttribPointer(shadowPosition, 2, GLES20.GL_FLOAT, false, 12, shadowVertices)
        shadowVertices.position(2)
        GLES20.glVertexAttribPointer(shadowAcross, 1, GLES20.GL_FLOAT, false, 12, shadowVertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(shadowPosition)
        GLES20.glDisableVertexAttribArray(shadowAcross)

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LESS)
        GLES20.glUseProgram(pageProgram)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(pageProgram, "uSize"), w, h)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(pageProgram, "uNormal"), normalX, normalY)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pageProgram, "uAxis"), axis)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pageProgram, "uRadius"), radius)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pageProgram, "uMirror"), mirror)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pageProgram, "uTexMatrix"), 1, false, texMatrix, 0)
        GLES20.glUniform4f(
            GLES20.glGetUniformLocation(pageProgram, "uPaper"),
            paper.left,
            paper.top,
            paper.right,
            paper.bottom,
        )
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, pageTexture[0])
        GLES20.glUniform1i(GLES20.glGetUniformLocation(pageProgram, "uTexture"), 0)
        val meshPosition = GLES20.glGetAttribLocation(pageProgram, "aUv")
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, meshBuffers[0])
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, meshBuffers[1])
        GLES20.glEnableVertexAttribArray(meshPosition)
        GLES20.glVertexAttribPointer(meshPosition, 2, GLES20.GL_FLOAT, false, 0, 0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, MESH_COLUMNS * MESH_ROWS * 6, GLES20.GL_UNSIGNED_SHORT, 0)
        GLES20.glDisableVertexAttribArray(meshPosition)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)

        check(EGL14.eglSwapBuffers(display, surface)) { "eglSwapBuffers: ${EGL14.eglGetError()}" }
    }

    fun release() {
        pageSurface?.release()
        pageSurfaceTexture?.release()
        // Release runs after GL failures too, when the context may be lost: its objects go with it then
        val current = context != EGL14.EGL_NO_CONTEXT &&
            surface != EGL14.EGL_NO_SURFACE &&
            EGL14.eglMakeCurrent(display, surface, surface, context)
        if (current) {
            GLES20.glDeleteTextures(1, pageTexture, 0)
            GLES20.glDeleteBuffers(2, meshBuffers, 0)
            GLES20.glDeleteProgram(pageProgram)
            GLES20.glDeleteProgram(shadowProgram)
        }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        surface = EGL14.EGL_NO_SURFACE
        context = EGL14.EGL_NO_CONTEXT
        pageSurface = null
        pageSurfaceTexture = null
    }

    private fun makeCurrent() {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent: ${EGL14.eglGetError()}" }
    }

    private fun uploadMesh() {
        val vertices = floatBuffer((MESH_COLUMNS + 1) * (MESH_ROWS + 1) * 2)
        for (row in 0..MESH_ROWS) {
            for (column in 0..MESH_COLUMNS) {
                vertices.put(column.toFloat() / MESH_COLUMNS)
                vertices.put(row.toFloat() / MESH_ROWS)
            }
        }
        vertices.position(0)
        val indices = ByteBuffer.allocateDirect(MESH_COLUMNS * MESH_ROWS * 6 * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
        for (row in 0..<MESH_ROWS) {
            for (column in 0..<MESH_COLUMNS) {
                val topLeft = row * (MESH_COLUMNS + 1) + column
                val bottomLeft = topLeft + MESH_COLUMNS + 1
                for (index in intArrayOf(topLeft, bottomLeft, topLeft + 1, topLeft + 1, bottomLeft, bottomLeft + 1)) {
                    indices.put(index.toShort())
                }
            }
        }
        indices.position(0)
        GLES20.glGenBuffers(2, meshBuffers, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, meshBuffers[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.capacity() * 4, vertices, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, meshBuffers[1])
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.capacity() * 2, indices, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }
}

private fun program(vertexSource: String, fragmentSource: String): Int {
    val program = GLES20.glCreateProgram()
    val vertexShader = shader(GLES20.GL_VERTEX_SHADER, vertexSource)
    val fragmentShader = shader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
    GLES20.glAttachShader(program, vertexShader)
    GLES20.glAttachShader(program, fragmentShader)
    GLES20.glLinkProgram(program)
    // Deleting a shader before it's attached frees it at once, so only now, when the program keeps them alive
    GLES20.glDeleteShader(vertexShader)
    GLES20.glDeleteShader(fragmentShader)
    val status = IntArray(1)
    GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
    check(status[0] != 0) { "Link failed: ${GLES20.glGetProgramInfoLog(program)}" }
    return program
}

private fun shader(type: Int, source: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    check(status[0] != 0) { "Compile failed: ${GLES20.glGetShaderInfoLog(shader)}" }
    return shader
}

private fun checkGl() {
    val error = GLES20.glGetError()
    check(error == GLES20.GL_NO_ERROR) { "GL error $error" }
}

private fun floatBuffer(size: Int): FloatBuffer =
    ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

private val CONFIG_ATTRIBS = intArrayOf(
    EGL14.EGL_RED_SIZE, 8,
    EGL14.EGL_GREEN_SIZE, 8,
    EGL14.EGL_BLUE_SIZE, 8,
    EGL14.EGL_ALPHA_SIZE, 8,
    EGL14.EGL_DEPTH_SIZE, 16,
    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
    EGL14.EGL_NONE,
)

private const val MESH_COLUMNS = 64
private const val MESH_ROWS = 96

// Of the page's width
private const val CURL_RADIUS = 0.11f
private const val CURL_TILT = 0.2f

// Of the curl's radius
private const val SHADOW_WIDTH = 1.4f
private const val SHADOW_STRENGTH = 0.45f

/*
 * A point at distance d past the axis wraps around a cylinder of radius r lying on the page: it rises along the
 * cylinder for half a turn, then lies flat again, face down, over the page. The height only orders what's on top.
 * vCos is the cosine of the page's angle there: below zero its back faces the reader.
 */
private const val PAGE_VERTEX_SHADER = """
attribute vec2 aUv;
uniform vec2 uSize;
uniform vec2 uNormal;
uniform float uAxis;
uniform float uRadius;
uniform float uMirror;
uniform mat4 uTexMatrix;
varying vec2 vTex;
varying float vCos;
varying float vLight;
varying vec2 vView;
const float PI = 3.14159265;

void main() {
    vec2 p = aUv * uSize;
    float d = dot(p, uNormal) - uAxis;
    float across = d;
    float height = 0.0;
    float cosine = 1.0;
    float light = 1.0;
    if (d <= 0.0) {
        // The lifted part shades the flat page next to it, most at a radius from the axis
        float t = -d / uRadius;
        light = 1.0 - 0.22 * t * exp(1.0 - t);
    } else if (d < PI * uRadius) {
        float angle = d / uRadius;
        across = uRadius * sin(angle);
        height = uRadius * (1.0 - cos(angle));
        cosine = cos(angle);
        light = 0.62 + 0.38 * cosine;
    } else {
        across = PI * uRadius - d;
        height = 2.0 * uRadius;
        cosine = -1.0;
    }
    vec2 q = p + uNormal * (across - d);
    float x = mix(q.x, uSize.x - q.x, uMirror) / uSize.x;
    gl_Position = vec4(x * 2.0 - 1.0, 1.0 - q.y / uSize.y * 2.0, -height / (2.0 * uRadius + 1.0), 1.0);
    float u = mix(aUv.x, 1.0 - aUv.x, uMirror);
    vTex = (uTexMatrix * vec4(u, 1.0 - aUv.y, 0.0, 1.0)).xy;
    vView = vec2(u, aUv.y);
    vCos = cosine;
    vLight = light;
}
"""

// The back is paper with the print showing through faintly, brightest where it lies flat
private const val PAGE_FRAGMENT_SHADER = """
#extension GL_OES_EGL_image_external : require
precision highp float;
uniform samplerExternalOES uTexture;
varying vec2 vTex;
varying float vCos;
varying float vLight;
varying vec2 vView;
// The paper within the page, left, top, right, bottom; the background around it neither curls nor shades
uniform vec4 uPaper;

void main() {
    if (any(lessThan(vView, uPaper.xy)) || any(greaterThan(vView, uPaper.zw))) discard;
    vec3 color = texture2D(uTexture, vTex).rgb;
    if (vCos < 0.0) {
        color = mix(color, vec3(0.93, 0.92, 0.9), 0.8) * (0.74 + 0.26 * -vCos);
    } else {
        color *= vLight;
    }
    gl_FragColor = vec4(color, 1.0);
}
"""

private const val SHADOW_VERTEX_SHADER = """
attribute vec2 aPos;
attribute float aAcross;
uniform vec2 uSize;
uniform float uMirror;
varying float vAcross;
varying vec2 vView;

void main() {
    float x = mix(aPos.x, uSize.x - aPos.x, uMirror) / uSize.x;
    gl_Position = vec4(x * 2.0 - 1.0, 1.0 - aPos.y / uSize.y * 2.0, 0.0, 1.0);
    vAcross = aAcross;
    vView = vec2(x, aPos.y / uSize.y);
}
"""

private const val SHADOW_FRAGMENT_SHADER = """
precision mediump float;
uniform float uStrength;
// The turning page's paper, taken for the one beneath too
uniform highp vec4 uPaper;
varying float vAcross;
varying highp vec2 vView;

void main() {
    if (any(lessThan(vView, uPaper.xy)) || any(greaterThan(vView, uPaper.zw))) discard;
    float fade = 1.0 - vAcross;
    gl_FragColor = vec4(0.0, 0.0, 0.0, uStrength * fade * fade);
}
"""
