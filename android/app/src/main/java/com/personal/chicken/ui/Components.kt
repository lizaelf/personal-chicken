package com.personal.chicken.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.personal.chicken.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.random.Random

/** The soft two-layer shadow the iOS app puts under cards and buttons. */
fun Modifier.chickenShadow(shape: RoundedCornerShape, enabled: Boolean = true): Modifier =
    if (!enabled) this else this.shadow(elevation = 3.dp, shape = shape, ambientColor = ChickenColors.shadow, spotColor = ChickenColors.shadow)

/** A tap with no ripple, as on iOS. */
@Composable
fun Modifier.plainClickable(role: Role = Role.Button, onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = role, onClick = onClick)

@Composable
fun HeadingLabel(text: String, size: TextUnit, color: Color = ChickenColors.fgPrimary, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(headingText(text), modifier = modifier, color = color, fontSize = size, lineHeight = lineHeightFor(size), maxLines = 1, textAlign = align)
}

@Composable
fun BodyLabel(text: String, size: TextUnit, color: Color = ChickenColors.fgPrimary, modifier: Modifier = Modifier, maxLines: Int = 1) {
    Text(bodyText(text), modifier = modifier, color = color, fontSize = size, lineHeight = lineHeightFor(size), maxLines = maxLines)
}

@Composable
fun ChickenPrimaryButton(title: String, icon: Int? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ChickenRadius.lg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .chickenShadow(shape)
            .background(ChickenColors.coral, shape)
            .plainClickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeadingLabel(title, ChickenSize.headline, ChickenColors.surface)
        if (icon != null) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(ChickenSize.iconMd), colorFilter = ColorFilter.tint(ChickenColors.surface))
        }
    }
}

@Composable
fun ChickenChip(title: String, icon: Int) {
    val shape = RoundedCornerShape(ChickenRadius.sm)
    Row(
        modifier = Modifier
            .height(28.dp)
            .border(1.dp, ChickenColors.strokeMuted, shape)
            .padding(start = ChickenSpace.sm, end = ChickenSpace.md),
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The clock is drawn on an artboard with its own margin, so it sits a little larger than the others.
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(if (icon == R.drawable.icon_time) 18.dp else 15.dp))
        BodyLabel(title, ChickenSize.callout)
    }
}

/** The + that logs a weigh-in: the icon radius (16), on the surface. */
@Composable
fun ChickenPlusButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(ChickenRadius.sm)
    Box(
        Modifier.size(51.dp).chickenShadow(shape).background(ChickenColors.surface, shape).plainClickable(onClick = onClick)
            .semantics { contentDescription = "Add weight" },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.icon_plus), contentDescription = null, modifier = Modifier.size(ChickenSize.iconMd))
    }
}

/** A text button: Gaegu headline in the secondary ink ("Skip", "Read all"). */
@Composable
fun ChickenTextButton(title: String, color: Color = ChickenColors.fgSecondary, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 44.dp).widthIn(min = 44.dp).plainClickable(onClick = onClick), contentAlignment = Alignment.Center) {
        HeadingLabel(title, ChickenSize.headline, color)
    }
}

/** A drawn ✕ in the secondary ink: closing is a way out, not the main action. */
@Composable
fun ChickenCloseButton(size: Dp = 40.dp, iconSize: Dp = 13.dp, onClick: () -> Unit) {
    Box(Modifier.size(size).plainClickable(onClick = onClick).semantics { contentDescription = "Close" }, contentAlignment = Alignment.Center) {
        CloseGlyph(iconSize, ChickenColors.fgSecondary)
    }
}

/** One height for every choice chip a finger picks (days, units): the 44 dp touch minimum. */
val DAY_CHIP_HEIGHT = 44.dp

/** Chips on the seven-column Workout days grid, so shorter rows (kg / lb) keep the same chip width. */
@Composable
fun ChickenDayChipRow(items: List<String>, selected: (String) -> Boolean, spoken: (String) -> String = { it }, onTap: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
        items.forEach { item ->
            val on = selected(item)
            Box(
                Modifier.weight(1f).height(DAY_CHIP_HEIGHT).background(if (on) ChickenColors.coral else ChickenColors.bgSoft, CircleShape)
                    .plainClickable { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onTap(item) }
                    .semantics { contentDescription = spoken(item); this.selected = on },
                contentAlignment = Alignment.Center,
            ) { BodyLabel(item, ChickenSize.callout, if (on) ChickenColors.surface else ChickenColors.fgSecondary) }
        }
        repeat(7 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A back chevron. */
@Composable
fun ChickenBackButton(onClick: () -> Unit) {
    Box(Modifier.size(32.dp).plainClickable(onClick = onClick).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(width = 8.dp, height = 14.dp)) {
            val w = 2.dp.toPx()
            drawLine(ChickenColors.fgPrimary, Offset(size.width, 0f), Offset(0f, size.height / 2), w, StrokeCap.Round)
            drawLine(ChickenColors.fgPrimary, Offset(0f, size.height / 2), Offset(size.width, size.height), w, StrokeCap.Round)
        }
    }
}

@Composable
fun ChickenAvatarButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(ChickenRadius.sm)
    Image(
        painterResource(R.drawable.avatar_chicken),
        contentDescription = "Settings",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(40.dp)
            .chickenShadow(shape)
            .clip(shape)
            .background(ChickenColors.surface)
            .plainClickable(onClick = onClick),
    )
}

enum class HomeTab(val title: String) { Home("Home"), Workouts("Workouts"), Statistics("Statistics") }

@Composable
fun ChickenTabBar(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(ChickenColors.canvas)
            .navigationBarsPadding()
            .padding(top = ChickenSpace.tabTop, bottom = 2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = ChickenSpace.gutter),
            horizontalArrangement = Arrangement.spacedBy(ChickenSpace.tabGap),
        ) {
            HomeTab.entries.forEach { tab ->
                val on = tab == selected
                val shape = RoundedCornerShape(ChickenRadius.md)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(ChickenSpace.tabHeight)
                        .chickenShadow(shape, enabled = on)
                        .background(if (on) ChickenColors.surface else Color.Transparent, shape)
                        .plainClickable(role = Role.Tab) {
                            if (!on) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(tab)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    HeadingLabel(tab.title, ChickenSize.body, if (on) ChickenColors.fgPrimary else ChickenColors.fgSecondary)
                }
            }
        }
    }
}

/** The full-screen paper: the app's canvas colour under the rice-paper grain. */
@Composable
fun PaperBackground(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(ChickenColors.canvas)) {
        PaperGrain(Modifier.fillMaxSize())
    }
}

/** The rice-paper grain, tiled, every other tile mirrored so the edges always meet without a seam. */
@Composable
fun PaperGrain(modifier: Modifier = Modifier) {
    val texture = ImageBitmap.imageResource(R.drawable.paper_texture)
    Canvas(modifier) {
        // Half the texture's pixel size in points, as on iOS, so the grain reads fine.
        val tileW = 236.dp.toPx()
        val tileH = 512.dp.toPx()
        var row = 0
        var y = 0f
        while (y < size.height) {
            var column = 0
            var x = 0f
            while (x < size.width) {
                val flipX = column % 2 == 1
                val flipY = row % 2 == 1
                drawContext.canvas.save()
                drawContext.canvas.translate(x + if (flipX) tileW else 0f, y + if (flipY) tileH else 0f)
                drawContext.canvas.scale(if (flipX) -1f else 1f, if (flipY) -1f else 1f)
                drawImage(
                    texture,
                    dstSize = IntSize(tileW.toInt() + 1, tileH.toInt() + 1),
                    blendMode = BlendMode.Multiply,
                )
                drawContext.canvas.restore()
                x += tileW
                column++
            }
            y += tileH
            row++
        }
    }
}

/**
 * Small flecks of grain that appear and fade in different places, 6 frames a second, as in frame-by-frame animation.
 * Each frame's flecks come from that frame's own seed, so a fleck keeps its place while it lives and the next ones
 * turn up somewhere else.
 */
@Composable
fun GrainFlecks(modifier: Modifier = Modifier, fps: Int = 6) {
    var frame by remember { mutableIntStateOf((System.currentTimeMillis() * fps / 1000).toInt()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1000L / fps)
            frame = (System.currentTimeMillis() * fps / 1000).toInt()
        }
    }
    val life = 3
    val ink = ChickenColors.fgPrimary
    Canvas(modifier) {
        val perFrame = max(1, (size.width * size.height / density / density / 10_000f * 0.9f).toInt())
        for (age in 0 until life) {
            val random = Random(frame - age)
            val fade = 1f - age.toFloat() / life
            repeat(perFrame) {
                val center = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
                val length = (1.5f + random.nextFloat() * 4f) * density
                val width = (0.8f + random.nextFloat() * 1.2f) * density
                val angle = random.nextFloat() * 180f
                val alpha = (0.08f + random.nextFloat() * 0.14f) * fade
                rotate(angle, pivot = center) {
                    drawRoundRect(
                        color = ink.copy(alpha = alpha),
                        topLeft = Offset(center.x - length / 2, center.y - width / 2),
                        size = Size(length, width),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(width / 2),
                    )
                }
            }
        }
    }
}

/** The workout card's fill: the warm radial wash, the sand dune, the rice paper and its flecks. */
@Composable
fun DuneCardBackground(showDune: Boolean = true, referenceHeight: Float = 525f, duneY: Float = 271f, duneHeight: Float = 257f) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        Image(painterResource(R.drawable.card_fill), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        if (showDune) {
            // Placed as on iOS: 612 wide on a 395-wide card, starting 108 to the left, `duneY` of `referenceHeight` down.
            val duneW = w * (612f / 395f)
            val duneH = h * (duneHeight / referenceHeight)
            Image(
                painterResource(R.drawable.card_dune),
                null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    // The dune is wider than the card; it is drawn at full size and the card's corners clip it.
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(duneW, duneH)
                    .graphicsLayer {
                        translationX = (w * (-108f / 395f)).toPx()
                        translationY = (h * (duneY / referenceHeight)).toPx()
                    },
            )
        }
        PaperGrain(Modifier.fillMaxSize())
        GrainFlecks(Modifier.fillMaxSize())
    }
}

/** Plays a folder of frames from `assets/frames/<name>` in a loop, with an optional pause on the last frame. */
@Composable
fun ChickenFrames(name: String, fps: Float, loopPause: Float = 0f, modifier: Modifier = Modifier, alignment: Alignment = Alignment.Center, playing: Boolean = true, placeholder: Int? = null) {
    val context = LocalContext.current
    // The first frame shows as soon as it decodes; the rest of the loop follows.
    val frames by produceState<List<ImageBitmap>>(emptyList(), name) {
        val files = withContext(Dispatchers.IO) { context.assets.list("frames/$name")?.sorted().orEmpty() }
        fun decode(file: String) = context.assets.open("frames/$name/$file").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        val first = withContext(Dispatchers.IO) { files.firstOrNull()?.let(::decode) } ?: return@produceState
        value = listOf(first)
        value = listOf(first) + withContext(Dispatchers.IO) { files.drop(1).mapNotNull(::decode) }
    }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(frames, fps, loopPause, playing) {
        // Paused, the chicken holds the frame it is on.
        if (frames.isEmpty() || !playing) return@LaunchedEffect
        val step = 1000f / fps
        val cycle = step * frames.size + loopPause * 1000f
        while (isActive) {
            val t = System.currentTimeMillis() % cycle.toLong()
            index = if (t >= step * frames.size) frames.size - 1 else (t / step).toInt().coerceIn(0, frames.size - 1)
            delay(step.toLong().coerceAtLeast(16))
        }
    }
    if (frames.isNotEmpty()) {
        Image(frames[index.coerceIn(0, frames.size - 1)], contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alignment = alignment)
    } else if (placeholder != null) {
        // Until the loop has decoded, the still chicken stands in, so the screen is never empty.
        Image(painterResource(placeholder), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alignment = alignment)
    } else {
        Spacer(modifier)
    }
}

/**
 * A label centred under a point [x] across a row [width] wide, but kept inside the row, so one by the edge never
 * pushes the row wider or runs off it.
 */
@Composable
fun CenteredLabel(text: String, x: Dp, width: Dp, color: Color, size: TextUnit) {
    androidx.compose.ui.layout.Layout(content = { BodyLabel(text, size, color) }) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minWidth = 0))
        val rowW = width.roundToPx()
        val left = (x.roundToPx() - placeable.width / 2).coerceIn(0, maxOf(0, rowW - placeable.width))
        layout(rowW, placeable.height) { placeable.place(left, 0) }
    }
}
