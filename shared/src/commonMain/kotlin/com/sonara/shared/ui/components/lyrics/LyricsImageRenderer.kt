/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.sonara.shared.ui.theme.getGradientColors

internal enum class LyricsImageBackground { SOLID, BLUR, GRADIENT }

internal data class LyricsImageStyle(
    val background: LyricsImageBackground = LyricsImageBackground.SOLID,
    val backgroundColor: Color = Color(0xFF242424),
    val textColor: Color = Color.White,
    val secondaryColor: Color = Color.White.copy(alpha = 0.7f),
    val alignment: TextAlign = TextAlign.Left,
    val textScale: Float = 1f,
    val contentScale: Float = 1f,
)

private fun DrawScope.drawCover(
    image: ImageBitmap,
    topLeft: Offset,
    side: Float,
) {
    val crop = minOf(image.width, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - crop) / 2, (image.height - crop) / 2),
        srcSize = IntSize(crop, crop),
        dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        filterQuality = FilterQuality.High,
    )
}

internal fun prepareLyricsArtwork(image: ImageBitmap): Pair<List<Color>, ImageBitmap> {
    val sample = ImageBitmap(64, 64)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, 64f)
    }
    val pixels = IntArray(64 * 64)
    sample.readPixels(pixels)
    val palette = lyricsArtworkPalette(pixels)
    val blurred = blurLyricsArtwork(pixels, 64, 64, 6)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        blurred.forEachIndexed { index, pixel ->
            drawRect(Color(pixel), Offset((index % 64).toFloat(), (index / 64).toFloat()), Size(1f, 1f))
        }
    }
    return palette to sample
}

internal fun renderLyricsImage(
    lyrics: String,
    title: String,
    artist: String,
    appName: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    sizePx: Int = 2160,
    story: Boolean = false,
    storyBackgroundColor: Color = style.backgroundColor,
    storyCardColor: Color = style.backgroundColor,
    storyTextColor: Color = style.textColor,
    storySecondaryColor: Color = style.secondaryColor,
    shareUrl: String? = null,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, if (story) sizePx * 16 / 9 else sizePx)
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val layout = lyricsImageLayout(style.contentScale, story)
    val contentScale = layout.contentScale
    val padding = layout.padding * scale
    val width = layout.lyricsWidth * scale
    val lyricsTop = layout.lyricsTop * scale
    val lyricsHeight = layout.lyricsHeight * scale
    val backgroundColor = if (story) storyBackgroundColor else style.backgroundColor
    val cardColor = if (story) storyCardColor else style.backgroundColor
    val textColor = if (story) storyTextColor else style.textColor
    val secondaryColor = if (story) storySecondaryColor else style.secondaryColor
    val lyricsInsetX = if (story) 18f * contentScale * scale else 0f
    val lyricsInsetY = if (story) 12f * contentScale * scale else 0f
    val textWidth = width - 2 * lyricsInsetX
    val textHeight = lyricsHeight - 2 * lyricsInsetY
    val textLeft = padding + lyricsInsetX
    val textStyle =
        TextStyle(
            color = textColor,
            fontWeight = FontWeight.Bold,
            textAlign = style.alignment,
        )

    fun lyricsText(size: Float) =
        buildAnnotatedString {
            lyrics.lines().forEachIndexed { index, line ->
                if (index > 0) {
                    withStyle(ParagraphStyle(lineHeight = (size * 0.5f).sp)) {
                        withStyle(SpanStyle(fontSize = (size * 0.5f).sp)) { append('\u200B') }
                    }
                }
                withStyle(ParagraphStyle(lineHeight = (size * 1.2f).sp)) { append(line) }
            }
        }

    fun measureLyrics(size: Float) =
        textMeasurer.measure(
            lyricsText(size),
            style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
            constraints = Constraints(minWidth = textWidth.toInt(), maxWidth = textWidth.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit =
        fitLyricsImageText(textHeight, style.textScale, maxFontSize = if (story) 34f else 50f) {
            measureLyrics(it).size.height.toFloat()
        }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val renderedLyricsHeight = lyricsLayout.size.height * fit.drawScale
    val footerTop =
        if (story) {
            minOf(layout.footerTop, layout.lyricsTop + 12f * contentScale + renderedLyricsHeight / scale + 18f * contentScale)
        } else {
            layout.footerTop
        }
    val cardBottom = if (story) footerTop + layout.footerHeight else 0f
    val cardHeight = if (story) cardBottom - layout.cardTop else 0f
    val verticalOffset =
        if (story) {
            maxOf(0f, ((layout.canvasHeight - cardHeight) / 2f) - layout.cardTop)
        } else {
            0f
        }
    val verticalOffsetPx = verticalOffset * scale
    val textTop =
        lyricsTop + lyricsInsetY + verticalOffsetPx +
            if (story) 0f else (textHeight - renderedLyricsHeight) / 2f
    val textClipHeight = if (story) renderedLyricsHeight else textHeight
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val path =
            Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(if (story) 0f else 20 * scale)))
            }
        clipPath(path) {
            drawRect(backgroundColor)
            if (!story) {
                when (style.background) {
                    LyricsImageBackground.SOLID -> {}

                    LyricsImageBackground.BLUR -> {
                        blurredArtwork?.let {
                            drawCover(it, Offset.Zero, size.width)
                            drawRect(Color.Black.copy(alpha = 0.3f))
                        }
                    }

                    LyricsImageBackground.GRADIENT -> {
                        val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                        drawRect(Brush.linearGradient(colors))
                    }
                }
            }
            if (story) {
                val cardTop = (layout.cardTop + verticalOffset) * scale
                val cardHeightPx = cardHeight * scale
                drawRoundRect(
                    cardColor,
                    topLeft = Offset(padding, cardTop),
                    size = Size(width, cardHeightPx),
                    cornerRadius = CornerRadius(28f * scale),
                )
            }
            artwork?.let {
                val topLeft = Offset(layout.artworkX * scale, (layout.artworkTop + verticalOffset) * scale)
                val artworkSide = layout.artworkSize * scale
                if (story) {
                    val artworkClip =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    topLeft.x,
                                    topLeft.y,
                                    topLeft.x + artworkSide,
                                    topLeft.y + artworkSide,
                                    CornerRadius(18 * scale),
                                ),
                            )
                        }
                    clipPath(artworkClip) { drawCover(it, topLeft, artworkSide) }
                } else {
                    drawCover(it, topLeft, artworkSide)
                }
            }

            fun label(
                text: String,
                x: Float,
                y: Float,
                fontSize: Float,
                color: Color,
                maxWidth: Float,
                shrinkToFit: Boolean = false,
            ) {
                fun measure(fontSize: Float) =
                    textMeasurer.measure(
                        text,
                        style =
                            TextStyle(
                                color = color,
                                fontSize = fontSize.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints =
                            Constraints(
                                minWidth = 0,
                                maxWidth = (maxWidth * scale).toInt(),
                            ),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                var resolvedFontSize = fontSize
                var textLayout = measure(resolvedFontSize)
                while (shrinkToFit && (textLayout.didOverflowWidth || (textLayout.lineCount > 0 && textLayout.isLineEllipsized(0))) &&
                    resolvedFontSize > 4f
                ) {
                    resolvedFontSize = (resolvedFontSize - 0.25f).coerceAtLeast(4f)
                    textLayout = measure(resolvedFontSize)
                }
                drawText(textLayout, topLeft = Offset(x * scale, y * scale))
            }
            val headerX =
                if (story && artwork != null) {
                    layout.artworkX + layout.artworkSize + 14f * contentScale
                } else if (story) {
                    layout.padding + 18f * contentScale
                } else if (artwork == null) {
                    layout.padding
                } else {
                    layout.padding + 96f * contentScale
                }
            val headerWidth =
                if (story && artwork != null) {
                    layout.lyricsWidth - (headerX - layout.padding) - 18f * contentScale
                } else if (story) {
                    layout.lyricsWidth - 36f * contentScale
                } else {
                    340f - layout.padding - headerX
                }
            label(
                title,
                headerX,
                layout.titleTop + verticalOffset,
                (if (story) 22f else 20f) * contentScale,
                textColor,
                headerWidth,
            )
            label(
                artist,
                headerX,
                layout.artistTop + verticalOffset,
                (if (story) 17f else 15f) * contentScale,
                secondaryColor,
                headerWidth,
            )
            val textX =
                textLeft +
                    when (style.alignment) {
                        TextAlign.Left -> 0f
                        TextAlign.Right -> textWidth * (1f - fit.drawScale)
                        else -> textWidth * (1f - fit.drawScale) / 2f
                    }
            clipRect(textLeft, textTop, textLeft + textWidth, textTop + textClipHeight) {
                translate(textX, textTop) {
                    scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) }
                }
            }
            val footerScale = scale * contentScale
            val circleRadius = (if (story) 10 else 22) * footerScale
            val circleCenter =
                Offset(
                    padding + (if (story) 28f else 22f) * footerScale,
                    (footerTop + verticalOffset) * scale + (if (story) 14 else 22) * footerScale,
                )
            // Hollow S: the glyph is punched out of its circle, so the
            // middle of the S is a hole showing the footer behind it.
            // Same size and place as before. The circle and punch-out run
            // in their own layer, otherwise DstOut would also erase the
            // background already drawn under the circle.
            val logoSide = (if (story) 15f else 30f) * footerScale
            drawContext.canvas.saveLayer(
                Rect(
                    circleCenter.x - circleRadius,
                    circleCenter.y - circleRadius,
                    circleCenter.x + circleRadius,
                    circleCenter.y + circleRadius,
                ),
                Paint(),
            )
            drawCircle(secondaryColor, radius = circleRadius, center = circleCenter)
            // Vector punch-out from the exact supplied sonara.svg paths
            // (viewBox 0 0 3084 3890), same glyph size/place the raster
            // occupied (94% of the square box, centred), so the share
            // footer S stays sharp instead of downscaling a PNG.
            val glyphHeight = logoSide * 0.94f
            val glyphWidth = glyphHeight * 3084f / 3890f
            val glyphMatrix =
                Matrix().apply {
                    translate(circleCenter.x - glyphWidth / 2f, circleCenter.y - glyphHeight / 2f)
                    scale(glyphWidth / 3084f, glyphHeight / 3890f)
                }
            SonaraShareSPaths.forEach { source ->
                drawPath(
                    path = Path().apply { addPath(source); transform(glyphMatrix) },
                    color = Color.Black,
                    blendMode = BlendMode.DstOut,
                )
            }
            drawContext.canvas.restore()
            label(
                appName,
                layout.padding + (if (story) 44f else 52f) * contentScale,
                footerTop + verticalOffset + (if (story) 8f else 13f) * contentScale,
                (if (story) 12f else 14f) * contentScale,
                secondaryColor,
                layout.lyricsWidth - (if (story) 62f else 52f) * contentScale,
            )
            if (story && shareUrl != null) {
                label(
                    shareUrl,
                    layout.padding + 44f * contentScale,
                    footerTop + verticalOffset + 20f * contentScale,
                    7f * contentScale,
                    secondaryColor,
                    layout.lyricsWidth - 62f * contentScale,
                    shrinkToFit = true,
                )
            }
        }
    }
    return bitmap
}

// Exact paths from the supplied sonara.svg (viewBox 0 0 3084 3890).
private val SonaraShareSPaths: List<Path> by lazy {
    listOf(
        "M1847.19 1428.74C2000.57 1528.21 2283.99 1694.93 2534.06 1854.42C2800.8 2024.47 2929.73 2167.29 2971.4 2434.58C3024.2 2773.57 2866.93 3046.43 2623.53 3199.8C2350.67 3372.07 1980.57 3504.33 1559.89 3633.82C1764.95 3440.98 1941.67 3193.69 1980.57 2938.06C2027.25 2624.64 1816.07 2386.24 1530.99 2226.75C1370.95 2137.28 1217.01 2085.04 1217.01 1922.77C1217.01 1717.16 1475.42 1536.55 1847.19 1428.74Z",
        "M1335.38 2120.61C1102.54 2000.02 885.808 1883.32 747.435 1667.14C585.722 1414.29 580.165 1200.34 760.772 950.271C906.369 748.547 1123.65 612.397 1398.18 502.921L2439.58 84.4686C2578.51 30.0086 2679.1 0 2785.79 0C2977.52 0 3083.99 128.37 3083.99 281.747C3083.99 394.557 3077.54 555.714 3073.1 694.643C3066.99 899.146 2978.63 1015.85 2779.13 1114.21C2599.63 1197.56 2087.82 1354.83 1833.3 1447.08C1654.92 1511.54 1488.76 1579.9 1371.5 1697.71C1250.91 1818.85 1238.13 1995.57 1335.38 2120.61Z",
        "M808.564 2620.75C1001.95 2556.84 1152 2516.83 1269.25 2525.72C1546 2538.5 1746.61 2748.01 1748.28 3025.86C1749.39 3262.04 1634.36 3466.55 1398.18 3587.69C1123.1 3728.84 784.669 3889.44 549.601 3890C235.623 3890 0 3646.04 0 3330.4C0 3138.67 66.6857 3005.3 200.057 2889.71C329.539 2778.57 585.723 2690.77 808.564 2620.75Z",
    ).map { PathParser().parsePathString(it).toPath() }
}
