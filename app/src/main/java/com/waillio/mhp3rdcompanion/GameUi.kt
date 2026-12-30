package com.waillio.mhp3rdcompanion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp

// Different periods and directions keep the small washi tile from forming a visible grid.
private fun ImageBitmap.paperGrain(scale: Float, angle: Float): ShaderBrush {
    val shader = ImageShader(this, TileMode.Mirror, TileMode.Mirror)
    shader.setLocalMatrix(android.graphics.Matrix().apply {
        setScale(scale, scale)
        postRotate(angle)
    })
    return ShaderBrush(shader)
}

internal val LocalGameUi = staticCompositionLocalOf { false }
internal val LocalSetGameUi = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

internal enum class GamePalette(
    val label: String,
    val backdrop: Color, val bar: Color, val banner: Color, val selection: Color,
    val paper: Color, val monsters: Color, val items: Color, val maps: Color,
    val charms: Color, val trim: Color
) {
    YUKUMO_WOOD("Yukumo Wood",
        Color(0xFF100E0D), Color(0xFF41291C), Color(0xFF70432B), Color(0xFF385429), Color(0xFFF3D9AE),
        Color(0xFF27556B), Color(0xFF486028), Color(0xFF973522), Color(0xFF613553), Color(0xFFE5B965)),
    GUILD_INDIGO("Guild Indigo",
        Color(0xFF080F1A), Color(0xFF102B46), Color(0xFF113D62), Color(0xFF38571D), Color(0xFFF6E6C9),
        Color(0xFF275D83), Color(0xFF36541E), Color(0xFF862721), Color(0xFF512E52), Color(0xFFF9BB49)),
    RED_LACQUER("Red Lacquer",
        Color(0xFF100A0A), Color(0xFF471514), Color(0xFF852D1F), Color(0xFF784822), Color(0xFFFCD4A9),
        Color(0xFF244558), Color(0xFF545C24), Color(0xFF9C2319), Color(0xFF642942), Color(0xFFF7BF5C)),
    BAMBOO_GROVE("Bamboo Grove",
        Color(0xFF09120F), Color(0xFF122F28), Color(0xFF295343), Color(0xFF876021), Color(0xFFE9E1BC),
        Color(0xFF245563), Color(0xFF345A29), Color(0xFF8C4022), Color(0xFF5B3951), Color(0xFFD3C885)),
    HONEY_PARCHMENT("Honey Parchment",
        Color(0xFF1A1007), Color(0xFF614429), Color(0xFF624026), Color(0xFF823C21), Color(0xFFF7E7C9),
        Color(0xFF365466), Color(0xFF576230), Color(0xFF9A4822), Color(0xFF714235), Color(0xFFFFD593)),
    TWILIGHT("Twilight",
        Color(0xFF100E1B), Color(0xFF31233E), Color(0xFF50334F), Color(0xFF245B62), Color(0xFFF1DCD1),
        Color(0xFF314977), Color(0xFF326051), Color(0xFF8D3437), Color(0xFF713E70), Color(0xFFE6BB9D)),
    BLUED_STEEL("Blued Steel",
        Color(0xFF101213), Color(0xFF282B2B), Color(0xFF424542), Color(0xFF4C6229), Color(0xFFE9E3D8),
        Color(0xFF2B5162), Color(0xFF505A25), Color(0xFF793B2B), Color(0xFF573750), Color(0xFFD9B368));

    fun shortcut(accent: Color?) = when (accent) {
        AppColors.Steel -> monsters
        AppColors.Moss -> items
        AppColors.Crimson -> maps
        AppColors.Plum -> charms
        else -> banner
    }

    companion object {
        fun restore(key: String?) = entries.firstOrNull { it.name == key } ?: YUKUMO_WOOD
    }
}

internal val LocalGamePalette = staticCompositionLocalOf { GamePalette.YUKUMO_WOOD }
internal val LocalSetGamePalette = staticCompositionLocalOf<(GamePalette) -> Unit> { {} }

internal enum class GamePanel { Backdrop, Paper, Bar, Selection, Banner }

@Composable
internal fun Modifier.gamePanel(
    panel: GamePanel,
    shape: Shape = RectangleShape,
    accent: Color? = null
): Modifier {
    if (!LocalGameUi.current) return this
    val texture = ImageBitmap.imageResource(when (panel) {
        GamePanel.Paper -> R.drawable.mh_washi
        GamePanel.Backdrop -> R.drawable.mh_cloth
        else -> R.drawable.mh_indigo
    })
    val palette = LocalGamePalette.current
    return drawWithCache {
        val paper = panel == GamePanel.Paper
        val tile = if (paper) texture.paperGrain(1.7f * density, 19f)
            else ShaderBrush(ImageShader(texture, TileMode.Mirror, TileMode.Mirror))
        val fibers = if (paper) texture.paperGrain(.83f * density, -34f) else null
        // Preserve the approved paper tint independently of grain intensity.
        val base = lerp(palette.paper, Color(0xFFF4EBDF), .10f)
        val outline = shape.createOutline(size, layoutDirection, this)
        val gold = palette.trim
        val line = 1.dp.toPx()
        val radius = 3.5.dp.toPx()
        val diamond = Path().apply {
            moveTo(0f, -radius)
            lineTo(radius, 0f)
            lineTo(0f, radius)
            lineTo(-radius, 0f)
            close()
        }
        val decorated = panel == GamePanel.Selection || panel == GamePanel.Banner
        // Keep both ornaments inside the cut corners, even on short headers.
        val inset = 10.dp.toPx()
        val marks = if (decorated && size.width > 4 * inset) {
            listOf(inset, size.width - inset).map { x ->
                Path().apply { addPath(diamond, Offset(x, size.height / 2f)) }
            }
        } else emptyList()
        onDrawWithContent {
            when (panel) {
                GamePanel.Backdrop -> {
                    drawRect(palette.backdrop)
                    drawRect(tile, alpha = .23f)
                }
                GamePanel.Paper -> {
                    drawOutline(outline, base)
                    drawOutline(outline, tile, alpha = .23f)
                    if (fibers != null) drawOutline(outline, fibers, alpha = .20f)
                }
                GamePanel.Selection -> drawRect(palette.selection)
                GamePanel.Banner -> drawOutline(outline, palette.shortcut(accent))
                GamePanel.Bar -> drawRect(palette.bar)
            }
            if (panel == GamePanel.Bar || decorated) {
                drawOutline(outline, tile, alpha = if (panel == GamePanel.Bar) .16f else .08f)
            }
            drawContent()
            if (panel == GamePanel.Bar || panel == GamePanel.Selection) {
                drawOutline(outline, gold.copy(.8f), style = Stroke(2 * line))
            }
            marks.forEach {
                drawPath(it, Color(0xFF832A16))
                drawPath(it, gold, style = Stroke(line))
            }
        }
    }
}
