package com.nova.player.engine

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import kotlin.math.min


class EnhanceParams {
    @Volatile var sharpen = 0f
    @Volatile var clarity = 0f
    @Volatile var hdrLook = 0f
    @Volatile var contrast = 1f
    @Volatile var saturation = 1f
    @Volatile var brightness = 0f
    @Volatile var upscale = false

    fun set(e: Enhance) {
        sharpen = e.sharpen; clarity = e.clarity; hdrLook = e.hdrLook
        contrast = e.contrast; saturation = e.saturation; brightness = e.brightness
        upscale = e.upscale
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

    init {
        try {
            program = GlProgram(VERTEX, FRAGMENT)
            program.setBufferAttribute(
                "aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        srcW = inputWidth; srcH = inputHeight
        return if (p.upscale && targetW > inputWidth && targetH > inputHeight) {
            val scale = min(targetW.toFloat() / inputWidth, targetH.toFloat() / inputHeight)
            Size((inputWidth * scale).toInt().coerceAtLeast(1), (inputHeight * scale).toInt().coerceAtLeast(1))
        } else {
            Size(inputWidth, inputHeight)
        }
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTex", inputTexId, 0)
            program.setFloatsUniform("uTexel", floatArrayOf(1f / srcW, 1f / srcH))
            program.setFloatUniform("uSharpen", p.sharpen)
            program.setFloatUniform("uClarity", p.clarity)
            program.setFloatUniform("uHdr", p.hdrLook)
            program.setFloatUniform("uContrast", p.contrast)
            program.setFloatUniform("uSaturation", p.saturation)
            program.setFloatUniform("uBrightness", p.brightness)
            program.setFloatUniform("uBicubic", if (p.upscale) 1f else 0f)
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
uniform float uSharpen;
uniform float uClarity;
uniform float uHdr;
uniform float uContrast;
uniform float uSaturation;
uniform float uBrightness;
uniform float uBicubic;
varying vec2 vTexCoord;

vec3 sampleAt(vec2 uv) { return texture2D(uTex, uv).rgb; }

vec3 catmullRomAxis(vec2 uv, vec2 axis) {
  vec2 texSize = 1.0 / uTexel;
  vec2 samplePos = uv * texSize;
  vec2 texPos1 = floor(samplePos - 0.5) + 0.5;
  vec2 f = samplePos - texPos1;
  vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
  vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
  vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
  vec2 w3 = f * f * (-0.5 + 0.5 * f);
  vec2 p0 = (texPos1 - 1.0) * uTexel;
  vec2 p1 = texPos1 * uTexel;
  vec2 p2 = (texPos1 + 1.0) * uTexel;
  vec2 p3 = (texPos1 + 2.0) * uTexel;
  vec3 c = vec3(0.0);
  c += sampleAt(vec2(p0.x, uv.y)) * w0.x * axis.x + sampleAt(vec2(uv.x, p0.y)) * w0.y * axis.y;
  c += sampleAt(vec2(p1.x, uv.y)) * w1.x * axis.x + sampleAt(vec2(uv.x, p1.y)) * w1.y * axis.y;
  c += sampleAt(vec2(p2.x, uv.y)) * w2.x * axis.x + sampleAt(vec2(uv.x, p2.y)) * w2.y * axis.y;
  c += sampleAt(vec2(p3.x, uv.y)) * w3.x * axis.x + sampleAt(vec2(uv.x, p3.y)) * w3.y * axis.y;
  return c;
}

void main() {
  vec3 c = uBicubic > 0.5
    ? mix(catmullRomAxis(vTexCoord, vec2(1.0, 0.0)), catmullRomAxis(vTexCoord, vec2(0.0, 1.0)), 0.5)
    : sampleAt(vTexCoord);

  if (uSharpen > 0.0) {
    vec3 n = sampleAt(vTexCoord + vec2(0.0, -uTexel.y));
    vec3 s = sampleAt(vTexCoord + vec2(0.0,  uTexel.y));
    vec3 e = sampleAt(vTexCoord + vec2( uTexel.x, 0.0));
    vec3 w = sampleAt(vTexCoord + vec2(-uTexel.x, 0.0));
    vec3 blur = (n + s + e + w) * 0.25;
    c += (c - blur) * uSharpen * 2.0;
  }

  if (uClarity > 0.0) {
    vec3 wide = vec3(0.0);
    wide += sampleAt(vTexCoord + uTexel * vec2( 2.0,  0.0));
    wide += sampleAt(vTexCoord + uTexel * vec2(-2.0,  0.0));
    wide += sampleAt(vTexCoord + uTexel * vec2( 0.0,  2.0));
    wide += sampleAt(vTexCoord + uTexel * vec2( 0.0, -2.0));
    wide *= 0.25;
    c += (c - wide) * uClarity * 0.8;
  }

  if (uHdr > 0.0) {
    vec3 lifted = mix(c, c + (1.0 - c) * c * 0.25, uHdr);
    vec3 curved = mix(lifted, smoothstep(0.0, 1.0, lifted), uHdr);
    float l = dot(curved, vec3(0.2126, 0.7152, 0.0722));
    vec3 vibrant = mix(vec3(l), curved, 1.0 + 0.35 * uHdr);
    c = mix(c, vibrant, uHdr);
  }

  float l2 = dot(c, vec3(0.2126, 0.7152, 0.0722));
  c = mix(vec3(l2), c, uSaturation);
  c = (c - 0.5) * uContrast + 0.5 + uBrightness;
  gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}"""
    }
}
