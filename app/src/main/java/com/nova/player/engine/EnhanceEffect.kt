package com.nova.player.engine

import android.content.Context
import android.opengl.GLES20
import android.os.SystemClock
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import kotlin.math.max
import kotlin.math.min

internal fun upscaleOutputDimensions(
    inputWidth: Int,
    inputHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
    upscale: Boolean,
): Pair<Int, Int> {
    if (!upscale || inputWidth <= 0 || inputHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) {
        return inputWidth to inputHeight
    }

    val displayLongSide = max(targetWidth, targetHeight)
    val displayShortSide = min(targetWidth, targetHeight)
    val isLandscape = inputWidth >= inputHeight
    val orientedTargetWidth = if (isLandscape) displayLongSide else displayShortSide
    val orientedTargetHeight = if (isLandscape) displayShortSide else displayLongSide
    val scale = min(
        orientedTargetWidth.toFloat() / inputWidth,
        orientedTargetHeight.toFloat() / inputHeight,
    )
    if (scale <= 1f) return inputWidth to inputHeight
    return (inputWidth * scale).toInt().coerceAtLeast(inputWidth) to
        (inputHeight * scale).toInt().coerceAtLeast(inputHeight)
}

class EnhanceParams {
    @Volatile var sharpen = 0f
    @Volatile var clarity = 0f
    @Volatile var hdrLook = 0f
    @Volatile var contrast = 1f
    @Volatile var saturation = 1f
    @Volatile var brightness = 0f
    @Volatile var upscale = false
    @Volatile private var transitionStartedAtMs = 0L

    fun set(e: Enhance) {
        sharpen = e.sharpen; clarity = e.clarity; hdrLook = e.hdrLook
        contrast = e.contrast; saturation = e.saturation; brightness = e.brightness
        upscale = e.upscale
    }

    fun beginTransition() {
        transitionStartedAtMs = SystemClock.elapsedRealtime()
    }

    fun finishTransition() {
        transitionStartedAtMs = 0L
    }

    fun transitionProgress(): Float {
        val startedAtMs = transitionStartedAtMs
        if (startedAtMs == 0L) return 1f
        return ((SystemClock.elapsedRealtime() - startedAtMs) / 850f).coerceIn(0f, 1f)
    }
}

@UnstableApi
class EnhanceEffect(private val params: EnhanceParams, private val targetW: Int, private val targetH: Int) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        EnhanceShader(useHdr, params, targetW, targetH)
}

@UnstableApi
private class EnhanceShader(
    useHdr: Boolean, private val p: EnhanceParams, private val targetW: Int, private val targetH: Int,
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram
    private var srcW = 1
    private var srcH = 1
    private var outW = 1
    private var outH = 1
    private var isUpscaling = false

    init {
        try {
            val fragment = if (useHdr) FRAGMENT.replace("precision mediump float;", "precision highp float;") else FRAGMENT
            program = GlProgram(VERTEX, fragment)
            program.setBufferAttribute(
                "aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        srcW = inputWidth; srcH = inputHeight
        val (outputWidth, outputHeight) =
            upscaleOutputDimensions(inputWidth, inputHeight, targetW, targetH, p.upscale)
        outW = outputWidth; outH = outputHeight
        isUpscaling = outputWidth > inputWidth || outputHeight > inputHeight
        return Size(outputWidth, outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTex", inputTexId, 0)
            program.setFloatsUniform("uTexel", floatArrayOf(1f / srcW, 1f / srcH))
            program.setFloatsUniform("uOutputTexel", floatArrayOf(1f / outW, 1f / outH))
            program.setFloatUniform("uSharpen", p.sharpen)
            program.setFloatUniform("uClarity", p.clarity)
            program.setFloatUniform("uHdr", p.hdrLook)
            program.setFloatUniform("uContrast", p.contrast)
            program.setFloatUniform("uSaturation", p.saturation)
            program.setFloatUniform("uBrightness", p.brightness)
            program.setFloatUniform("uBicubic", if (isUpscaling) 1f else 0f)
            program.setFloatUniform("uTransition", p.transitionProgress())
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try { program.delete() } catch (e: GlUtil.GlException) { throw VideoFrameProcessingException(e) }
    }

    companion object {
        private const val VERTEX = """
attribute vec4 aFramePosition;
varying vec2 vTexCoord;
void main() {
  gl_Position = aFramePosition;
  vTexCoord = aFramePosition.xy * 0.5 + 0.5;
}"""

        private const val FRAGMENT = """
precision mediump float;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform vec2 uOutputTexel;
uniform float uSharpen;
uniform float uClarity;
uniform float uHdr;
uniform float uContrast;
uniform float uSaturation;
uniform float uBrightness;
uniform float uBicubic;
uniform float uTransition;
varying vec2 vTexCoord;

vec3 sampleAt(vec2 uv) {
  vec2 halfTexel = uTexel * 0.5;
  return texture2D(uTex, clamp(uv, halfTexel, vec2(1.0) - halfTexel)).rgb;
}

float cubicWeight(float x) {
  x = abs(x);
  if (x <= 1.0) return 1.5 * x * x * x - 2.5 * x * x + 1.0;
  if (x < 2.0) return -0.5 * x * x * x + 2.5 * x * x - 4.0 * x + 2.0;
  return 0.0;
}

vec3 sampleBicubic(vec2 uv) {
  vec2 pixel = uv / uTexel - 0.5;
  vec2 base = floor(pixel);
  vec2 fraction = pixel - base;
  vec3 color = vec3(0.0);
  float totalWeight = 0.0;
  for (int y = -1; y <= 2; y++) {
    float wy = cubicWeight(float(y) - fraction.y);
    for (int x = -1; x <= 2; x++) {
      float weight = cubicWeight(float(x) - fraction.x) * wy;
      vec2 sampleUv = (base + vec2(float(x), float(y)) + 0.5) * uTexel;
      color += sampleAt(sampleUv) * weight;
      totalWeight += weight;
    }
  }
  return color / max(totalWeight, 0.0001);
}

vec3 filmicCurve(vec3 x) {
  x = max(x, vec3(0.0));
  float luma = dot(x, vec3(0.2126, 0.7152, 0.0722));
  float mapped = (luma * (2.51 * luma + 0.03)) / (luma * (2.43 * luma + 0.59) + 0.14);
  mapped /= 0.803797;
  return x * (mapped / max(luma, 0.0001));
}

void main() {
  vec3 original = sampleAt(vTexCoord);
  vec3 c = uBicubic > 0.5
    ? sampleBicubic(vTexCoord)
    : original;

  if (uSharpen > 0.0) {
    vec3 blur = sampleAt(vTexCoord) * 4.0;
    blur += (sampleAt(vTexCoord + uOutputTexel * vec2( 1.0, 0.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2(-1.0, 0.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2( 0.0, 1.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2( 0.0,-1.0))) * 2.0;
    blur += sampleAt(vTexCoord + uOutputTexel * vec2( 1.0, 1.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2(-1.0, 1.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2( 1.0,-1.0))
      + sampleAt(vTexCoord + uOutputTexel * vec2(-1.0,-1.0));
    blur *= 0.0625;
    vec3 detail = c - blur;
    float detailLuma = abs(dot(detail, vec3(0.2126, 0.7152, 0.0722)));
    c += detail * uSharpen * 2.2 * smoothstep(0.001, 0.018, detailLuma);
  }

  if (uClarity > 0.0) {
    vec3 wide = vec3(0.0);
    wide += sampleAt(vTexCoord + uOutputTexel * vec2( 2.0,  0.0));
    wide += sampleAt(vTexCoord + uOutputTexel * vec2(-2.0,  0.0));
    wide += sampleAt(vTexCoord + uOutputTexel * vec2( 0.0,  2.0));
    wide += sampleAt(vTexCoord + uOutputTexel * vec2( 0.0, -2.0));
    wide *= 0.25;
    c += (c - wide) * uClarity * 1.2;
  }

  if (uHdr > 0.0) {
    vec3 curved = filmicCurve(c);
    float luma = dot(curved, vec3(0.2126, 0.7152, 0.0722));
    curved += vec3(0.07 * (1.0 - luma) * (1.0 - luma));
    float liftedLuma = dot(curved, vec3(0.2126, 0.7152, 0.0722));
    vec3 vibrant = mix(vec3(liftedLuma), curved, 1.0 + 0.05 * uHdr);
    c = mix(c, min(vibrant, vec3(1.0)), uHdr);
  }

  float l2 = dot(c, vec3(0.2126, 0.7152, 0.0722));
  c = mix(vec3(l2), c, uSaturation);
  c = (c - 0.5) * uContrast + 0.5 + uBrightness;
  vec3 enhanced = clamp(c, 0.0, 1.0);
  float progress = clamp(uTransition, 0.0, 1.0);
  float revealX = mix(-0.02, 1.02, progress);
  vec3 outputColor = mix(original, enhanced, step(vTexCoord.x, revealX));
  float seamDistance = abs(vTexCoord.x - revealX);
  float seam = (1.0 - smoothstep(0.001, 0.004, seamDistance))
    * (1.0 - smoothstep(0.94, 1.0, progress));
  float glow = exp(-seamDistance * 150.0) * (1.0 - progress) * 0.3;
  outputColor = mix(outputColor, vec3(0.45, 0.9, 1.0), max(seam, glow));
  gl_FragColor = vec4(outputColor, 1.0);
}"""
    }
}
