package com.nova.player.data

/**
 * Common utilities and constants for Nova Player.
 */

object AccentPalette {
    val colors = listOf(
        "violet", "indigo", "blue", "cyan", "teal",
        "green", "lime", "yellow", "amber", "orange", "deep orange",
    )
}

data class ColorSwatch(val name: String, val hex: String, val description: String)

val COLOR_SWATCHES = listOf(
    ColorSwatch("Violet", "#6750A4", "Purple-violet gradient"),
    ColorSwatch("Indigo", "#4F81B9", "Blue-violet"),
    ColorSwatch("Blue", "#2E7D32", "Classic blue"),
    ColorSwatch("Cyan", "#26A69A", "Bright cyan"),
    ColorSwatch("Teal", "#00BCD4", "Fresh teal"),
    ColorSwatch("Green", "#4CAF50", "Lush green"),
    ColorSwatch("Lime", "#CDDC39", "Fresh lime"),
    ColorSwatch("Yellow", "#FFEB3B", "Sunny yellow"),
    ColorSwatch("Amber", "#FFC107", "Warm amber"),
    ColorSwatch("Orange", "#FF9800", "Zesty orange"),
    ColorSwatch("Deep Orange", "#FF5722", "Rich red-orange"),
)

const val SUB_POS_MODE_FIXED = 0
const val SUB_POS_MODE_AUTO = 1
const val SUB_POS_MODE_ON_PICTURE = 2

/** Retained shader source for the video enhancement renderer. */
fun createEnhanceShader(): String = """
    precision mediump float;
    uniform sampler2D uTexture;
    uniform vec2 uResolution;
    uniform float uSharpen;
    uniform float uClarity;
    uniform float uContrast;
    uniform float uSaturation;
    uniform float uBrightness;
    uniform float uHDRIntensity;
    uniform bool uUpscaleEnabled;
    uniform int uInputWidth;
    uniform int uOutputWidth;
    varying vec2 vTexCoord;

    void main() {
        vec2 texelSize = 1.0 / uResolution;
        vec2 uv = vTexCoord;
        vec4 col = texture2D(uTexture, uv);
        if (uHDRIntensity > 0.0) {
            col.rgb = pow(max(col.rgb, vec3(0.0)), vec3(1.0 - uHDRIntensity * 0.1));
        }
        col.rgb = (col.rgb - 0.5) * uContrast + 0.5 + uBrightness;
        float gray = dot(col.rgb, vec3(0.299, 0.587, 0.114));
        col.rgb = mix(vec3(gray), col.rgb, uSaturation);
        vec4 left = texture2D(uTexture, uv - vec2(texelSize.x, 0.0));
        vec4 right = texture2D(uTexture, uv + vec2(texelSize.x, 0.0));
        vec4 up = texture2D(uTexture, uv - vec2(0.0, texelSize.y));
        vec4 down = texture2D(uTexture, uv + vec2(0.0, texelSize.y));
        col += (col - (left + right + up + down) * 0.25) * (uSharpen + uClarity);
        gl_FragColor = clamp(col, 0.0, 1.0);
    }
""".trimIndent()

fun generateNaturalSortComparator(): (String, String) -> Int = { a, b -> naturalSort(a, b) }
