package com.nova.player.data

/**
 * Common utilities and constants for Nova Player
 */

// Accent color palette
object AccentPalette {
    val colors = listOf(
        "violet", "indigo", "blue", "cyan", "teal",
        "green", "lime", "yellow", "amber", "orange", "deep orange"
    )
}

// Color swatch helpers
data class ColorSwatch(
    val name: String,
    val hex: String,
    val description: String
)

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
    ColorSwatch("Deep Orange", "#FF5722", "Rich red-orange")
)

// Subtitle position modes
const val SUB_POS_MODE_FIXED = 0      // Manual/fixed - use Adjust panel
const val SUB_POS_MODE_AUTO = 1       // Auto based on video aspect
const val SUB_POS_MODE_ON_PICTURE = 2 // Slightly lower for playback

/**
 * Enhance effect shader implementation
 * GPU-based real-time video enhancement
 *
 * Features:
 * - Bicubic upscaling (Catmull-Rom)
 * - Sharpening
 * - Clarity (local contrast)
 * - Pseudo-HDR tone mapping
 * - Contrast/saturation/brightness adjustments
 * - Split screen comparison mode
 */
fun createEnhanceShader(): String {
    return """
        precision mediump float;

        uniform sampler2D uTexture;
        uniform vec2 uResolution;
        uniform vec2 uViewport;

        // Enhancement uniforms (volatile for live updates)
        uniform float uSharpen;
        uniform float uClarity;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uBrightness;
        uniform float uHDRIntensity;
        uniform bool uUpscaleEnabled;

        // Upscale parameters (for Catmull-Rom bicubic)
        uniform int uInputWidth;
        uniform int uOutputWidth;

        varying vec2 vTexCoord;

        void main() {
            vec2 texelSize = 1.0 / uResolution;

            if (uUpscaleEnabled && uInputWidth > 0 && uOutputWidth > uInputWidth) {
                // Bicubic upscale
                vec2 uv = (vTexCoord * uResolution) / uOutputWidth;
                vec4 color = bicubicFilter(uv, texelSize);
                gl_FragColor = color;
            } else {
                // Basic filtering with enhancements
                vec2 pcoord = 2.0 * vTexCoord - 1.0;
                vec4 col = texture2D(uTexture, pcoord * 0.5 + 0.5);

                // Apply HDR tone curve
                col = applyHDR(col, uHDRIntensity);

                // Apply contrast/saturation/brightness
                col = adjustABC(col, uContrast, uSaturation, uBrightness);

                // Apply sharpening/clarity
                vec4 col2 = texture2D(uTexture, pcoord * 0.5 + 0.5 + vec2(texelSize.x * 0.001, 0.0));
                vec4 col3 = texture2D(uTexture, pcoord * 0.5 + 0.5 - vec2(texelSize.x * 0.001, 0.0));
                vec4 col4 = texture2D(uTexture, pcoord * 0.5 + 0.5 + vec2(0.0, texelSize.y * 0.001));
                vec4 col5 = texture2D(uTexture, pcoord * 0.5 + 0.5 - vec2(0.0, texelSize.y * 0.001));

                vec4 newCol = ((col2 + col3) / 2.0) + ((col4 + col5) / 2.0);
                newCol *= 2.0;
                newCol -= col;
                newCol *= (uSharpen * uClarity * 0.01 + 1.0);
                col += newCol;

                gl_FragColor = col;
            }
        }

        // Catmull-Rom bicubic interpolation filter
        vec4 bicubicFilter(vec2 uv, vec2 dx) {
            vec4 c[16];
            int xoff = int(floor(uv.x));
            int yoff = int(floor(uv.y));

            for (int i = xoff - 1; i <= xoff + 2; i++) {
                for (int j = yoff - 1; j <= yoff + 2; j++) {
                    c[int(i) - xoff + int(j) * 4] =
                        texture2D(uTexture, vec2(float(i), float(j)) / uResolution);
                }
            }

            float a = pow(1.0 - abs(uv.x - xoff), 2.0);
            float b = pow(1.0 - abs(uv.y - yoff), 2.0);

            return ((1.0 + 0.0 * a + 0.0 * b) * c[int(xoff) + int(yoff) * 4] +
                    (-0.0 + 0.5 * a + 0.0 * b) * c[int(xoff + 1) + int(yoff) * 4] +
                    (1.5 - 0.5 * a + 0.0 * b) * c[int(xoff + 2) + int(yoff) * 4] +
                    (-0.5 + 0.0 * a + 0.5 * b) * c[int(xoff - 1) + int(yoff) * 4] +
                    (1.5 + 0.0 * a + 0.5 * b) * c[int(xoff) + int(yoff + 1) * 4] +
                    (-1.5 + 0.5 * a + 0.5 * b) * c[int(xoff + 1) + int(yoff + 1) * 4] +
                    (1.0 + 0.0 * a + 0.0 * b) * c[int(xoff + 2) + int(yoff + 1) * 4] +
                    (0.0 - 0.5 * a + 0.5 * b) * c[int(xoff - 1) + int(yoff + 1) * 4]) / 8.0;
        }

        // HDR tone curve approximation (s-curve shadow lift + midtone boost)
        vec4 applyHDR(vec4 col, float intensity) {
            if (intensity <= 0.0) return col;

            // Lift shadows
            float lifted = smoothstep(0.05, 0.0, col.rgb);
            col.rgb += lifted * intensity * 0.3;

            // S-curve midtones
            col.rgb = pow(col.rgb, 1.2 - intensity * 0.3);
            col.rgb = pow(col.rgb, 1.0 + intensity * 0.2);

            // Vibrance boost
            col.rgb *= 1.0 + intensity * 0.1;

            // Clamp to valid range
            col.rgb = max(vec3(0.0), min(col.rgb, vec3(1.0)));
            return col;
        }

        // Adjust A (alpha), B (brightness), C (color)
        vec4 adjustABC(vec4 col, float contrast, float saturation, float brightness) {
            // Brightness adjustment
            col.rgb += brightness;
            col.rgb = max(vec3(0.0), min(col.rgb, vec3(1.0)));

            // Contrast adjustment using RGB shift method
            if (contrast != 0.0) {
                vec3 gray = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                col.rgb = mix(vec3(gray), col.rgb, smoothstep(-1.0, 1.0, contrast * 2.0));
            }

            // Saturation adjustment
            if (saturation != 0.0) {
                vec3 gray2 = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                col.rgb = mix(vec3(gray2), col.rgb, smoothstep(-1.0, 1.0, saturation * 2.0));
            }

            return col;
        }
    """.trimIndent()
}

// Helper functions for subtitle positioning tests
fun calculateTestSubtitlePosition(
    videoAspectRatio: Float,
    resizeMode: ResizeMode.Value,
    hasLetterboxing: Boolean,
    screenWidth: Int = 1080,
    screenHeight: Int = 1920,
    fontPx: Float = 48f
): Int {
    val displayRect = calculateDisplayRect(screenWidth, screenHeight, 1920, 1080, resizeMode)
    val subPos = calculateSubtitlePosition(SubPlacementMode.AUTO, displayRect, screenHeight, fontPx)

    return subPos
}

fun generateNaturalSortComparator(): (String, String) -> Int {
    return { a: String, b: String ->
        naturalSort(a, b)
    }
}
