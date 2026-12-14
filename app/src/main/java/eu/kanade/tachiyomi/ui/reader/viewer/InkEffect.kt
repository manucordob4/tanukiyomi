// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package eu.kanade.tachiyomi.ui.reader.viewer

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Tanukiyomi-specific file
 *
 * Makes pages look printed: ink spreads a little into the paper next to it, and its edges stand out as if lit from
 * the top left. Runs on the GPU over whatever the reader draws, so it follows zoom and costs no decoding time.
 */
val isInkEffectSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** [bleed] and [relief] go from 0 to 1. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun inkRenderEffect(bleed: Float, relief: Float): androidx.compose.ui.graphics.RenderEffect {
    val shader = RuntimeShader(INK_SHADER).apply {
        setFloatUniform("bleed", bleed)
        setFloatUniform("relief", relief)
    }
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

private const val INK_SHADER = """
uniform shader content;
uniform float bleed;
uniform float relief;

half luma(half3 color) {
    return dot(color, half3(0.299, 0.587, 0.114));
}

half4 main(float2 position) {
    half4 color = content.eval(position);
    half4 left = content.eval(position + float2(-1.5, 0.0));
    half4 right = content.eval(position + float2(1.5, 0.0));
    half4 up = content.eval(position + float2(0.0, -1.5));
    half4 down = content.eval(position + float2(0.0, 1.5));

    // Ink spreads into the lighter paper next to it, never the other way.
    half4 spread = (left + right + up + down) * 0.25;
    if (luma(spread.rgb) < luma(color.rgb)) {
        color.rgb = mix(color.rgb, spread.rgb, half(bleed));
    }

    // Light from the top left: edges facing it brighten, the others fall into shadow.
    float slopeX = float(luma(right.rgb) - luma(left.rgb));
    float slopeY = float(luma(down.rgb) - luma(up.rgb));
    float shade = clamp((slopeX + slopeY) * 2.0, -1.0, 1.0);
    float strength = shade < 0.0 ? 0.6 : 0.3;
    // Colours are premultiplied, so none may pass the pixel's own alpha
    color.rgb = clamp(color.rgb * half(1.0 + shade * strength * relief), half3(0.0), half3(color.a));
    return color;
}
"""
