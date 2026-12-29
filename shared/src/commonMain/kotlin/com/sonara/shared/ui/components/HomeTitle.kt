package com.sonara.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.app_name
import com.sonara.shared.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.time.Clock

// Seasonal header treatment adapted from the Sonara upstream mechanism (GPL-3.0):
// Santa hat + falling snow through December, fireworks on New Year's Eve/Day.
private enum class HolidaySeason { CHRISTMAS, NEW_YEAR }

private fun holidaySeason(date: LocalDate): HolidaySeason? {
    val month = date.month.number
    return when {
        (month == 12 && date.day == 31) || (month == 1 && date.day == 1) -> HolidaySeason.NEW_YEAR
        month == 12 -> HolidaySeason.CHRISTMAS
        else -> null
    }
}

private fun today(): LocalDate =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

@Composable
private fun rememberHolidaySeason(): HolidaySeason? {
    var date by remember { mutableStateOf(today()) }
    LaunchedEffect(Unit) {
        while (true) {
            date = today()
            val midnight = date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(TimeZone.currentSystemDefault())
            delay(midnight - Clock.System.now())
        }
    }
    return holidaySeason(date)
}

/** Sonara S (direct from the supplied sonara.svg) followed by the app name; the S wears a Santa hat in December. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeTitle(
    modifier: Modifier = Modifier,
    showName: Boolean = true,
) {
    val season = rememberHolidaySeason()
    // Golden-ratio (phi = 1.618) lockup: the visible gap between the S glyph and
    // the name is logo / phi^2 = 30 / 2.618 = 11.5dp. The glyph fills 75% of its
    // box width, leaving ~4dp of built-in side padding, so the layout gap is
    // 11.5 - 4 = 8dp. The Santa hat overhangs the glyph by ~2dp, so December
    // adds 4dp (overhang + breathing room) to keep the same visual rhythm.
    // 30dp (not 34dp) keeps the S and its hat clear of the 48dp floating pill's
    // top/bottom edges: the centred box leaves 9dp above and below.
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        SeasonalLogo(
            season,
            Modifier
                .padding(end = if (season == null) 8.dp else 12.dp)
                .size(30.dp),
        )
        if (showName) Text(
            text = stringResource(Res.string.app_name),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLargeEmphasized,
            // Optical centre: the text cap height sits above its line-box centre,
            // so nudge down 1dp to line up with the S glyph centre.
            modifier = Modifier.offset(y = 1.dp),
        )
    }
}

@Composable
private fun SeasonalLogo(
    season: HolidaySeason?,
    modifier: Modifier,
) {
    val onDark = LocalContentColor.current.luminance() > 0.5f
    val snow = if (onDark) Color(0xFFCFE8FF) else Color(0xFF4A8FC7)
    val sparks =
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
            if (onDark) Color(0xFFFFD166) else Color(0xFFB27A00),
        )
    val reducedMotion = rememberReducedMotion()
    // Plays once per visit, then rests so an idle Home page draws no extra frames.
    val progress = remember(season) { Animatable(0f) }
    LaunchedEffect(season, reducedMotion) {
        if (season == null || reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, tween(6_000, easing = LinearEasing))
        }
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            when (season) {
                HolidaySeason.CHRISTMAS -> drawSnow(progress.value, snow)
                HolidaySeason.NEW_YEAR -> drawFireworks(progress.value, sparks)
                null -> Unit
            }
        }
        // The S is drawn as a vector from the supplied sonara.svg paths and
        // gradients, so it stays sharp at header size instead of downscaling
        // a raster. Same glyph size/position as before (94.5% of the box).
        Canvas(Modifier.fillMaxSize()) { drawSonaraS() }
        if (season == HolidaySeason.CHRISTMAS) {
            Canvas(Modifier.fillMaxSize()) { drawHat() }
        }
    }
}


// Exact paths and silver gradients from the supplied sonara.svg
// (viewBox 0 0 3084 3890). Parsed once; scaled per draw.
private val SonaraSPaths: List<Pair<Path, List<Pair<Float, Color>>>> by lazy {
    listOf(
        "M1847.19 1428.74C2000.57 1528.21 2283.99 1694.93 2534.06 1854.42C2800.8 2024.47 2929.73 2167.29 2971.4 2434.58C3024.2 2773.57 2866.93 3046.43 2623.53 3199.8C2350.67 3372.07 1980.57 3504.33 1559.89 3633.82C1764.95 3440.98 1941.67 3193.69 1980.57 2938.06C2027.25 2624.64 1816.07 2386.24 1530.99 2226.75C1370.95 2137.28 1217.01 2085.04 1217.01 1922.77C1217.01 1717.16 1475.42 1536.55 1847.19 1428.74Z" to
            listOf(
                0f to Color(0xFF2C2C2C), 0.03f to Color(0xFF414141), 0.08f to Color(0xFF626262),
                0.15f to Color(0xFF838383), 0.23f to Color(0xFFA1A1A1), 0.34f to Color(0xFFBCBCBC),
                0.46f to Color(0xFFCCCCCC), 0.6f to Color(0xFFD7D7D7), 0.75f to Color(0xFFDDDDDD),
                1f to Color(0xFFE3E3E3),
            ),
        "M1335.38 2120.61C1102.54 2000.02 885.808 1883.32 747.435 1667.14C585.722 1414.29 580.165 1200.34 760.772 950.271C906.369 748.547 1123.65 612.397 1398.18 502.921L2439.58 84.4686C2578.51 30.0086 2679.1 0 2785.79 0C2977.52 0 3083.99 128.37 3083.99 281.747C3083.99 394.557 3077.54 555.714 3073.1 694.643C3066.99 899.146 2978.63 1015.85 2779.13 1114.21C2599.63 1197.56 2087.82 1354.83 1833.3 1447.08C1654.92 1511.54 1488.76 1579.9 1371.5 1697.71C1250.91 1818.85 1238.13 1995.57 1335.38 2120.61Z" to
            listOf(0f to Color(0xFFE5E5E5), 0.65f to Color(0xFFE4E4E4), 1f to Color(0xFFE1E1E1)),
        "M808.564 2620.75C1001.95 2556.84 1152 2516.83 1269.25 2525.72C1546 2538.5 1746.61 2748.01 1748.28 3025.86C1749.39 3262.04 1634.36 3466.55 1398.18 3587.69C1123.1 3728.84 784.669 3889.44 549.601 3890C235.623 3890 0 3646.04 0 3330.4C0 3138.67 66.6857 3005.3 200.057 2889.71C329.539 2778.57 585.723 2690.77 808.564 2620.75Z" to
            listOf(0f to Color(0xFFE5E5E5), 0.5f to Color(0xFFE4E4E4), 1f to Color(0xFFE0E0E0)),
    ).map { (data, stops) -> PathParser().parsePathString(data).toPath() to stops }
}

private val SonaraSGradients =
    listOf(
        Offset(1856.09f, 1433.74f) to Offset(2361.79f, 2923.06f),
        Offset(1767.17f, 839.129f) to Offset(2961.96f, 1233.69f),
        Offset(655.743f, 3089.77f) to Offset(1556f, 3478.77f),
    )

private fun DrawScope.drawSonaraS() {
    // Snap the glyph bounds to whole physical pixels. The paths themselves are
    // the exact supplied SVG vectors; fractional bounds only add avoidable
    // anti-aliasing softness when the 30dp header mark is rasterised.
    val glyphHeight = round(size.height * 0.945f).coerceAtLeast(1f)
    val glyphWidth = round(glyphHeight * 3084f / 3890f).coerceAtLeast(1f)
    val scaleX = glyphWidth / 3084f
    val scaleY = glyphHeight / 3890f
    val offset =
        Offset(
            round((size.width - glyphWidth) / 2f),
            round((size.height - glyphHeight) / 2f),
        )
    val matrix =
        Matrix().apply {
            translate(offset.x, offset.y)
            scale(scaleX, scaleY)
        }
    SonaraSPaths.forEachIndexed { index, (source, stops) ->
        val path = Path().apply { addPath(source); transform(matrix) }
        val (start, end) = SonaraSGradients[index]
        drawPath(
            path = path,
            brush =
                Brush.linearGradient(
                    colorStops = *stops.toTypedArray(),
                    start = offset + Offset(start.x * scaleX, start.y * scaleY),
                    end = offset + Offset(end.x * scaleX, end.y * scaleY),
                ),
        )
    }
}

// Hat drawn in a 1000-unit space over the S glyph (glyph spans roughly x 130-870, y 30-970).
private fun DrawScope.drawHat() {
    val red = Color(0xFFD32F2F)
    val trim = Color(0xFFFAF7F2)
    val outline = Color(0xFF7F1D1D)
    withTransform({
        scale(size.width / 1000f, size.height / 1000f, Offset.Zero)
        // Tilted up, but lifted only a little: at -90 the hat tip touched the
        // floating pill's top edge. -55 keeps the tilt with clear space above.
        translate(0f, -55f)
        rotate(-20f, Offset(630f, 170f))
    }) {
        val body =
            Path().apply {
                moveTo(470f, 150f)
                cubicTo(500f, -10f, 610f, -110f, 730f, -95f)
                cubicTo(815f, -85f, 870f, -20f, 885f, 60f)
                cubicTo(840f, 10f, 795f, 5f, 755f, 20f)
                cubicTo(780f, 65f, 790f, 110f, 790f, 150f)
                close()
            }
        val stroke = Stroke(width = 26f)
        drawPath(body, red)
        drawPath(body, outline, style = stroke)
        drawRoundRect(outline, Offset(440f, 105f), Size(385f, 95f), CornerRadius(48f), style = stroke)
        drawRoundRect(trim, Offset(440f, 105f), Size(385f, 95f), CornerRadius(48f))
        drawCircle(outline, 54f, Offset(885f, 72f), style = stroke)
        drawCircle(trim, 54f, Offset(885f, 72f))
    }
}

private class Snowflake(
    val x: Float,
    val y: Float,
    val radius: Float,
    val falls: Int,
)

// Flake x positions stay inside the logo box: outside it they were clipped by
// the floating pill's rounded edge (left/bottom) or crowded the app name.
private val Snowflakes =
    listOf(
        Snowflake(0.08f, 0.18f, 2.6f, 2),
        Snowflake(0.06f, 0.80f, 1.8f, 2),
        Snowflake(0.92f, 0.12f, 1.8f, 3),
        Snowflake(0.94f, 0.52f, 2.6f, 2),
        Snowflake(0.88f, 0.88f, 2.1f, 2),
    )

private fun DrawScope.drawSnow(
    progress: Float,
    color: Color,
) {
    // Fall within the box only, so no flake is cut off by the pill's edge.
    val top = 0.04f
    val height = 0.92f
    Snowflakes.forEach { flake ->
        val y = top + (flake.y - top + progress * flake.falls * height).mod(height)
        val edge = minOf(y - top, top + height - y) / 0.2f
        val sway = 0.05f * sin(progress * flake.falls * 2f * PI.toFloat())
        val center = Offset((flake.x + sway) * size.width, y * size.height)
        repeat(3) { arm ->
            val angle = PI.toFloat() * (arm / 3f + 0.5f)
            val reach = Offset(cos(angle), sin(angle)) * flake.radius.dp.toPx()
            drawLine(
                color = color,
                start = center - reach,
                end = center + reach,
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round,
                alpha = edge.coerceIn(0f, 1f),
            )
        }
    }
}

private class Firework(
    val center: Offset,
    val radius: Float,
    val rays: Int,
    val color: Int,
    val start: Float,
    val end: Float,
    val rests: Boolean = false,
)

private val Fireworks =
    listOf(
        Firework(Offset(1.04f, 0.14f), 0.34f, 9, 2, 0f, 0.28f),
        Firework(Offset(0.0f, 0.24f), 0.30f, 8, 1, 0.14f, 0.42f),
        Firework(Offset(1.10f, 0.72f), 0.28f, 8, 0, 0.30f, 0.58f),
        Firework(Offset(0.18f, 0.12f), 0.32f, 9, 2, 0.46f, 0.74f),
        Firework(Offset(1.0f, 0.10f), 0.34f, 9, 2, 0.62f, 0.90f, rests = true),
        Firework(Offset(0.0f, 0.28f), 0.26f, 8, 1, 0.70f, 0.96f, rests = true),
        Firework(Offset(1.12f, 0.70f), 0.22f, 7, 0, 0.76f, 1f, rests = true),
    )

private fun DrawScope.drawFireworks(
    progress: Float,
    colors: List<Color>,
) {
    Fireworks.forEach { firework ->
        val elapsed = ((progress - firework.start) / (firework.end - firework.start)).coerceIn(0f, 1f)
        val burst = if (firework.rests) elapsed * 0.55f else elapsed
        if (burst <= 0f || burst >= 1f) return@forEach
        val radius = firework.radius * size.width
        val center = Offset(firework.center.x * size.width, firework.center.y * size.height)
        val head = 1f - (1f - burst) * (1f - burst)
        val tail = burst * burst
        val alpha = ((1f - burst) / 0.4f).coerceAtMost(1f)
        repeat(firework.rays) { ray ->
            val angle = 2f * PI.toFloat() * ray / firework.rays - PI.toFloat() / 2f
            val direction = Offset(cos(angle), sin(angle)) * radius
            drawLine(
                color = colors[firework.color],
                start = center + direction * tail.coerceAtLeast(0.25f * head),
                end = center + direction * head,
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                alpha = alpha,
            )
        }
    }
}
