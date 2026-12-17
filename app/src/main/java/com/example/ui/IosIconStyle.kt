package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Plumbing
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.data.OrderStatus
import com.example.data.BusinessFirm
import com.example.data.CompanyDetailsStore
import com.example.data.OrderPhotoHelper
import com.example.data.bi
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import java.util.Locale
import kotlin.math.abs

/**
 * Classic iOS / iPhone Liquid Glass palette, glassmorphism primitives, and glossy squircle icons.
 */
object IosPalette {
    val SystemBlue = Color(0xFF007AFF)
    val SystemBlueDark = Color(0xFF0051D5)
    val SystemIndigo = Color(0xFF5856D6)
    val SystemIndigoDark = Color(0xFF3634A3)
    val SystemTeal = Color(0xFF32ADE6)
    val SystemTealDark = Color(0xFF007EA7)
    val SystemGreen = Color(0xFF34C759)
    val SystemGreenDark = Color(0xFF248A3D)
    val SystemOrange = Color(0xFFFF9500)
    val SystemOrangeDark = Color(0xFFD97706)
    val SystemPurple = Color(0xFFAF52DE)
    val SystemPurpleDark = Color(0xFF7E22CE)
    val SystemPink = Color(0xFFFF2D55)
    val SystemPinkDark = Color(0xFFD70015)
    val SystemMint = Color(0xFF00C7BE)
    val SystemMintDark = Color(0xFF0D9488)
    val FolderSkyTop = Color(0xFFFFC88A)
    val FolderSkyBottom = Color(0xFFF58F38)
    val FolderTabBlue = Color(0xFFF7A052)
    val FolderAmberTop = Color(0xFFFFD56B)
    val FolderAmberBottom = Color(0xFFFFA03A)
    val FolderAmberTab = Color(0xFFF0AD3C)
    val FolderIndigoTop = Color(0xFFFFB47B)
    val FolderIndigoBottom = Color(0xFFE87A35)
    val FolderIndigoTab = Color(0xFFF28F4B)

    val GradientPairs: List<Pair<Color, Color>> = listOf(
        SystemBlue to SystemBlueDark,
        SystemTeal to SystemTealDark,
        SystemIndigo to SystemIndigoDark,
        SystemGreen to SystemGreenDark,
        SystemOrange to SystemOrangeDark,
        SystemPurple to SystemPurpleDark,
        SystemMint to SystemMintDark,
        SystemPink to SystemPinkDark
    )

    fun gradientForKey(key: String): Pair<Color, Color> {
        val clean = key.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty()) return SystemBlue to SystemBlueDark
        val idx = abs(clean.hashCode()) % GradientPairs.size
        return GradientPairs[idx]
    }

    fun roundedIconForItem(name: String, category: String = ""): ImageVector {
        val combined = "$name $category".lowercase(Locale.ROOT)
        return when {
            combined.contains("pipe") || combined.contains("cpvc") || combined.contains("upvc") ||
                combined.contains("pvc") || combined.contains("elbow") || combined.contains("tee") ||
                combined.contains("coupler") || combined.contains("valve") || combined.contains("tap") ||
                combined.contains("bath") || combined.contains("sanitary") || combined.contains("sink") ||
                combined.contains("shower") -> Icons.Rounded.Plumbing

            combined.contains("wire") || combined.contains("cable") || combined.contains("switch") ||
                combined.contains("socket") || combined.contains("mcb") || combined.contains("fan") ||
                combined.contains("motor") || combined.contains("pump") -> Icons.Rounded.ElectricalServices

            combined.contains("led") || combined.contains("bulb") || combined.contains("light") ||
                combined.contains("tube") || combined.contains("lamp") -> Icons.Rounded.Lightbulb

            combined.contains("paint") || combined.contains("polish") || combined.contains("primer") ||
                combined.contains("solvent") || combined.contains("oil") || combined.contains("glue") ||
                combined.contains("adhesive") || combined.contains("seal") || combined.contains("water") -> Icons.Rounded.WaterDrop

            combined.contains("bolt") || combined.contains("nut") || combined.contains("screw") ||
                combined.contains("nail") || combined.contains("hinge") || combined.contains("lock") ||
                combined.contains("handle") || combined.contains("clamp") || combined.contains("hardware") -> Icons.Rounded.Hardware

            combined.contains("tool") || combined.contains("wrench") || combined.contains("plier") ||
                combined.contains("hammer") || combined.contains("cutter") || combined.contains("drill") -> Icons.Rounded.Build

            combined.contains("machine") || combined.contains("bearing") || combined.contains("gear") ||
                combined.contains("steel") || combined.contains("iron") -> Icons.Rounded.PrecisionManufacturing

            combined.contains("bottle") || combined.contains("jar") || combined.contains("tank") ||
                combined.contains("drum") -> Icons.Rounded.LocalDrink

            combined.contains("kitchen") || combined.contains("cooker") || combined.contains("utensil") -> Icons.Rounded.Kitchen
            combined.contains("bag") || combined.contains("pack") || combined.contains("pouch") -> Icons.Rounded.ShoppingBag
            combined.contains("box") || combined.contains("carton") || combined.contains("set") -> Icons.Rounded.Widgets
            combined.contains("price") || combined.contains("rate") -> Icons.Rounded.Sell
            combined.contains("new") -> Icons.Rounded.AutoAwesome
            category.isNotBlank() -> Icons.Rounded.Category
            else -> Icons.Rounded.Inventory2
        }
    }
}

/**
 * Ambient luminous iOS Liquid Glass wallpaper backdrop.
 * Renders soft pearl/sky/lavender/aqua orbs (light) or midnight sapphire/aurora orbs (dark)
 * behind the entire app so every frosted glass surface visibly glows and refracts depth.
 */
@Composable
fun IosGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        content = content
    )
}

/**
 * Reusable diagonal specular glass border brush (bright white top-left highlight -> soft cool-slate bottom-right).
 */
@Composable
fun iosGlassBorderBrush(
    accentTint: Color? = null
): Brush {
    val semantic = LocalBdEntColors.current
    val topColor = semantic.glassBorderTop
    val bottomColor = accentTint?.copy(alpha = if (semantic.isDark) 0.45f else 0.36f)
        ?: semantic.glassBorderBottom
    return Brush.linearGradient(
        colors = listOf(topColor, topColor.copy(alpha = 0.65f), bottomColor)
    )
}

/**
 * Reusable diagonal specular glass border stroke.
 */
@Composable
fun iosGlassBorderStroke(
    width: Dp = 1.2.dp,
    accentColor: Color? = null
): BorderStroke {
    return BorderStroke(
        width = width,
        brush = iosGlassBorderBrush(accentTint = accentColor)
    )
}

/**
 * Soft Neumorphic Pearl / Frosted Glass Card used app-wide.
 * Renders a tactile 3D extruded pearl surface with bright white top-left specular bevel
 * and soft diffused cool-slate shadow.
 */
@Composable
fun IosGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false,
    accentBorderColor: Color? = null,
    tintOverlay: Color = Color.Transparent,
    elevation: Dp = 9.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val borderColor = accentBorderColor?.copy(alpha = 0.42f) ?: Color(0xFFE2E8F0)
    val shadowColor = Color(0xFF64748B)

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation.coerceAtMost(8.dp),
                shape = shape,
                ambientColor = shadowColor.copy(alpha = 0.22f),
                spotColor = shadowColor.copy(alpha = 0.26f),
                clip = false
            )
            .clip(shape)
            .background(Color.White)
            .let { base -> if (tintOverlay != Color.Transparent) base.background(tintOverlay) else base }
            .border(width = 1.dp, color = borderColor, shape = shape)
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
        content = content
    )
}

/**
 * Recessed Soft Well (used for search inputs, item preview wells, and Qty/Rate/GST trays).
 */
@Composable
fun NeumorphicWell(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    tintColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val fill = tintColor ?: Color(0xFFF8FAFC)
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, color = Color(0xFFE2E8F0), shape = shape),
        content = content
    )
}

/**
 * Floating Circular Icon Button (Back, Download, Edit, Split, Delete in Top Bars).
 */
@Composable
fun NeumorphicCircleButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = Brush.linearGradient(listOf(Color.White, Color.White))
    val rimBrush = Brush.linearGradient(listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1)))
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = Color(0xFF8FA4C2).copy(alpha = 0.45f),
                spotColor = Color(0xFF8FA4C2).copy(alpha = 0.50f),
                clip = false
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(width = 1.2.dp, brush = rimBrush, shape = CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        content = content
    )
}

/**
 * Vibrant Glowing Gradient Pill Button (Orange CTA, Coral FAB, Red/Amber/Green/Purple status actions).
 */
@Composable
fun NeumorphicGlowPill(
    startColor: Color,
    endColor: Color,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    elevation: Dp = 10.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val effectiveAlpha = if (enabled) 1f else 0.55f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = endColor.copy(alpha = 0.55f * effectiveAlpha),
                spotColor = endColor.copy(alpha = 0.65f * effectiveAlpha),
                clip = false
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        startColor.copy(alpha = effectiveAlpha),
                        endColor.copy(alpha = effectiveAlpha)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
                ),
                shape = shape
            )
            .let { base -> if (onClick != null) base.clickable(enabled = enabled, onClick = onClick) else base },
        content = content
    )
}

/**
 * Status Light Pill Button (`Pending` / `Dispatch` / `Delivered` / `Not Stock`).
 * Whichever status matches the current order/item status (`selected == true`) visibly blinks
 * like an illuminated LED status light (pulsing glow, brightness flash, luminous border, and
 * blinking indicator dot), while non-active statuses stay calm & dimmed.
 */
@Composable
fun BlinkingStatusPillButton(
    status: OrderStatus,
    label: String,
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    modifier: Modifier = Modifier
) {
    val (gradStart, gradEnd, textTint) = when (status) {
        OrderStatus.PENDING -> Triple(Color(0xFFFF6B6B), Color(0xFFF04438), Color(0xFFD92D20))
        OrderStatus.DISPATCHED -> Triple(Color(0xFFFFC043), Color(0xFFF59E0B), Color(0xFFB45309))
        OrderStatus.DELIVERED -> Triple(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF047857))
        OrderStatus.NOT_STOCK -> Triple(Color(0xFFA78BFA), Color(0xFF8B5CF6), Color(0xFF6D28D9))
        OrderStatus.CANCELLED -> Triple(Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155))
    }

    if (selected) {
        val infiniteTransition = rememberInfiniteTransition(label = "status_light_blink_${status.name}")
        val blinkPulse = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blink_pulse"
        ).value

        val fillAlpha = 0.44f + (0.56f * blinkPulse)
        val glowElevation = (4f + (10f * blinkPulse)).dp
        val borderAlpha = 0.35f + (0.65f * blinkPulse)
        val dotAlpha = 0.25f + (0.75f * blinkPulse)

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .shadow(
                    elevation = glowElevation,
                    shape = shape,
                    ambientColor = gradEnd.copy(alpha = 0.35f + 0.60f * blinkPulse),
                    spotColor = gradEnd.copy(alpha = 0.40f + 0.60f * blinkPulse),
                    clip = false
                )
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            gradStart.copy(alpha = fillAlpha),
                            gradEnd.copy(alpha = fillAlpha)
                        )
                    )
                )
                .background(Color.White.copy(alpha = 0.20f * blinkPulse))
                .border(
                    width = 1.6.dp,
                    color = Color.White.copy(alpha = borderAlpha),
                    shape = shape
                )
                .let { base -> if (onClick != null) base.clickable(enabled = enabled, onClick = onClick) else base }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .shadow(
                            elevation = (3f * blinkPulse).dp,
                            shape = CircleShape,
                            ambientColor = Color.White,
                            spotColor = Color.White,
                            clip = false
                        )
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = dotAlpha))
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        val interactiveAlpha = if (enabled) 1f else 0.55f
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            gradStart.copy(alpha = 0.14f * interactiveAlpha),
                            gradEnd.copy(alpha = 0.19f * interactiveAlpha)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = gradEnd.copy(alpha = 0.46f * interactiveAlpha),
                    shape = shape
                )
                .let { base -> if (onClick != null) base.clickable(enabled = enabled, onClick = onClick) else base }
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = textTint.copy(alpha = interactiveAlpha),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

data class OrderStatusSegment(
    val status: OrderStatus,
    val count: Int,
    val label: String
)

/**
 * Single unified live status progress block for outer Order Cards.
 * - Single status (e.g. 5 Items Pending): full glowing block blinking in that status color.
 * - Mixed statuses (e.g. 4 Dispatch + 1 Pending): splits proportionally inside the same single block,
 *   where EACH segment blinks in its own status color (Amber for Dispatch, Red for Pending,
 *   Green for Delivered, Purple for Not Stock) with live blinking LED dots.
 */
@Composable
fun OrderLiveStatusProgressBlock(
    segments: List<OrderStatusSegment>,
    totalItems: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (segments.isEmpty()) return

    val infiniteTransition = rememberInfiniteTransition(label = "order_live_status_block_blink")
    val primaryPulse = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 580, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "primary_pulse"
    ).value

    fun colorsFor(status: OrderStatus): Pair<Color, Color> = when (status) {
        OrderStatus.PENDING -> Color(0xFFFF6B6B) to Color(0xFFF04438)
        OrderStatus.DISPATCHED -> Color(0xFFFFC043) to Color(0xFFF59E0B)
        OrderStatus.DELIVERED -> Color(0xFF34D399) to Color(0xFF10B981)
        OrderStatus.NOT_STOCK -> Color(0xFFA78BFA) to Color(0xFF8B5CF6)
        OrderStatus.CANCELLED -> Color(0xFF64748B) to Color(0xFF475569)
    }

    val shape = RoundedCornerShape(14.dp)
    val dominantEnd = colorsFor(segments.maxByOrNull { it.count }?.status ?: segments.first().status).second
    val isSingle = segments.size == 1
    val blockHeight = if (isSingle) 46.dp else 54.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(blockHeight)
            .shadow(
                elevation = (4f + 8f * primaryPulse).dp,
                shape = shape,
                ambientColor = dominantEnd.copy(alpha = 0.30f + 0.45f * primaryPulse),
                spotColor = dominantEnd.copy(alpha = 0.35f + 0.50f * primaryPulse),
                clip = false
            )
            .clip(shape)
            .background(Color(0xFF0F172A).copy(alpha = 0.08f))
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val safeTotal = totalItems.coerceAtLeast(segments.sumOf { it.count }).coerceAtLeast(1)
            val minShare = when (segments.size) {
                1 -> 1f
                2 -> 0.34f
                3 -> 0.27f
                else -> 0.22f
            }

            segments.forEachIndexed { index, seg ->
                val (gradStart, gradEnd) = colorsFor(seg.status)
                // Alternate pulse subtly across adjacent segments so each color visibly blinks independently
                val segPulse = if (index % 2 == 0) primaryPulse else (1f - primaryPulse * 0.85f).coerceIn(0f, 1f)
                val fillAlpha = 0.48f + (0.52f * segPulse)
                val dotAlpha = 0.28f + (0.72f * segPulse)
                val shareWeight = maxOf(seg.count.toFloat() / safeTotal.toFloat(), minShare)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(shareWeight)
                        .fillMaxHeight()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    gradStart.copy(alpha = fillAlpha),
                                    gradEnd.copy(alpha = fillAlpha)
                                )
                            )
                        )
                        .background(Color.White.copy(alpha = 0.18f * segPulse))
                ) {
                    if (isSingle) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .shadow(
                                        elevation = (4f * segPulse).dp,
                                        shape = CircleShape,
                                        ambientColor = Color.White,
                                        spotColor = Color.White,
                                        clip = false
                                    )
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = dotAlpha))
                            )
                            Text(
                                text = "${seg.count} ${if (seg.count == 1) "Item" else "Items"} ${seg.label}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.5.dp)
                                        .shadow(
                                            elevation = (3f * segPulse).dp,
                                            shape = CircleShape,
                                            ambientColor = Color.White,
                                            spotColor = Color.White,
                                            clip = false
                                        )
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = dotAlpha))
                                )
                                Text(
                                    text = "${seg.count} ${if (seg.count == 1) "Item" else "Items"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = seg.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.96f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (index < segments.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.82f))
                    )
                }
            }
        }

        // Luminous outer border frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.4.dp,
                    color = Color.White.copy(alpha = 0.40f + 0.50f * primaryPulse),
                    shape = shape
                )
        )
    }
}

/**
 * Circular Glowing Radial Status Orb (matches Pending / Dispatched / Delivered / Not Stock cards).
 */
@Composable
fun NeumorphicStatusOrb(
    color: Color,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = color.copy(alpha = 0.42f),
                spotColor = color.copy(alpha = 0.48f),
                clip = false
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.34f),
                        color.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.85f)
                    )
                )
            )
            .border(width = 1.2.dp, color = Color.White.copy(alpha = 0.85f), shape = CircleShape)
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.44f)
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = color,
                    spotColor = color
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.35f), color),
                        center = Offset(0.3f, 0.3f)
                    )
                )
        )
    }
}

/**
 * Dynamic Firm Logo Avatar used across Dashboard top firm cards, Left Taskbar active firm badge,
 * Team/Backup screen, and Login header.
 * Shows the Main Admin's uploaded custom firm logo (`logoBase64`) when set; otherwise renders
 * a crisp modern vector emblem tailored for BD Enterprises, Sharda Sales Corporation (SSC),
 * or Shree Narayan Group (SNG) — replacing the old static BD logo.
 */
@Composable
fun FirmLogoAvatar(
    firm: BusinessFirm,
    logoBase64: String = "",
    size: Dp = 44.dp,
    circular: Boolean = false,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(firm, logoBase64) {
        if (logoBase64.isNotBlank()) {
            CompanyDetailsStore.decodeLogoBase64(logoBase64, targetSizePx = 220)
        } else {
            null
        }
    }
    val shape = if (circular) CircleShape else RoundedCornerShape(size * 0.28f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = "${firm.defaultName} Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (circular) 2.dp else 3.dp)
                    .clip(shape)
            )
        } else {
            Image(
                painter = painterResource(id = CompanyDetailsStore.defaultLogoDrawableRes(firm)),
                contentDescription = "${firm.defaultName} Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (circular) 2.dp else 3.dp)
                    .clip(shape)
            )
        }
    }
}

/**
 * Luminous iPhone Liquid Glass Hero Header container with multi-stop Apple blue gradient,
 * glowing floating orbs, inner glass sheen, and specular highlight edge.
 */
@Composable
fun IosGlassHeroContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val semantic = LocalBdEntColors.current
    val theme = LocalAppThemePreset.current
    val isDark = semantic.isDark
    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = theme.primary.copy(alpha = 0.24f),
                spotColor = theme.primaryDeep.copy(alpha = 0.28f),
                clip = false
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(
                            theme.darkHeroStart,
                            theme.darkHeroMid,
                            theme.darkHeroEnd
                        )
                    } else {
                        listOf(
                            theme.lightHeroStart,
                            theme.lightHeroMid,
                            theme.lightHeroEnd
                        )
                    }
                )
            )
            .drawBehind {
                // Specular diagonal glass highlight sweep
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.22f),
                        0.45f to Color.White.copy(alpha = 0.04f),
                        1f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.75f, size.height)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.10f),
                        radius = size.height * 0.95f
                    ),
                    radius = size.height * 0.95f,
                    center = Offset(size.width * 0.92f, size.height * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.paletteStop4.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 1.05f),
                        radius = size.height * 0.70f
                    ),
                    radius = size.height * 0.70f,
                    center = Offset(size.width * 0.16f, size.height * 1.05f)
                )
            }
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.16f),
                        theme.paletteStop4.copy(alpha = 0.36f)
                    )
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * Authentic iPhone / iOS continuous-corner squircle icon badge with glossy vertical gradient,
 * inner glass reflection, specular rim, and crisp rounded glyph.
 */
@Composable
fun IosSquircleIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    size: Dp = 44.dp,
    topColor: Color = IosPalette.SystemBlue,
    bottomColor: Color = IosPalette.SystemBlueDark,
    iconTint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val cornerRadius = (size.value * 0.26f).dp
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (size >= 56.dp) 6.dp else 3.dp,
                shape = shape,
                ambientColor = bottomColor.copy(alpha = 0.36f),
                spotColor = bottomColor.copy(alpha = 0.42f),
                clip = false
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.12f))
                ),
                shape = shape
            )
    ) {
        // iOS Liquid Glass top specular sheen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.32f),
                        0.45f to Color.White.copy(alpha = 0.06f),
                        1f to Color.Transparent
                    )
                )
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

/**
 * iPhone Files-style glossy rounded folder icon. If [photoBase64] is non-blank, renders the photo
 * inside a sleek iOS squircle frame with a crisp glass border; otherwise draws a luminous Apple Files-style
 * layered folder icon via Compose Canvas.
 */
@Composable
fun IosFolderIcon(
    photoBase64: String,
    folderName: String,
    isSubGroup: Boolean = false,
    isNewItemsFolder: Boolean = false,
    size: Dp = 54.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(photoBase64) {
        OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)?.asImageBitmap()
    }
    val cornerRadius = (size.value * 0.26f).dp
    val shape = RoundedCornerShape(cornerRadius)

    val clickableMod = modifier
        .size(size)
        .let { base -> if (onClick != null) base.clip(shape).clickable(onClick = onClick) else base }

    if (imageBitmap != null) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = iosGlassBorderStroke(width = 1.dp),
            shadowElevation = if (size >= 64.dp) 4.dp else 2.dp,
            modifier = clickableMod
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = folderName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
        }
    } else {
        val (topColor, bottomColor, tabColor) = when {
            isNewItemsFolder -> Triple(
                IosPalette.FolderAmberTop,
                IosPalette.FolderAmberBottom,
                IosPalette.FolderAmberTab
            )
            isSubGroup -> Triple(
                IosPalette.FolderIndigoTop,
                IosPalette.FolderIndigoBottom,
                IosPalette.FolderIndigoTab
            )
            else -> Triple(
                IosPalette.FolderSkyTop,
                IosPalette.FolderSkyBottom,
                IosPalette.FolderTabBlue
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = clickableMod
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = (size.value * 0.04f).dp, vertical = (size.value * 0.06f).dp)
            ) {
                val w = this.size.width
                val h = this.size.height
                val r = w * 0.14f

                // Back folder tab
                val backPath = Path().apply {
                    moveTo(0f, h * 0.20f)
                    quadraticTo(0f, h * 0.05f, r, h * 0.05f)
                    lineTo(w * 0.36f, h * 0.05f)
                    quadraticTo(w * 0.44f, h * 0.05f, w * 0.49f, h * 0.14f)
                    lineTo(w * 0.54f, h * 0.21f)
                    lineTo(w - r, h * 0.21f)
                    quadraticTo(w, h * 0.21f, w, h * 0.21f + r)
                    lineTo(w, h * 0.85f)
                    lineTo(0f, h * 0.85f)
                    close()
                }
                drawPath(path = backPath, color = tabColor)

                // Front glossy iOS folder pocket
                val frontTop = h * 0.25f
                val frontHeight = h - frontTop
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, bottomColor),
                        startY = frontTop,
                        endY = h
                    ),
                    topLeft = Offset(0f, frontTop),
                    size = Size(w, frontHeight),
                    cornerRadius = CornerRadius(r, r)
                )

                // Crisp Liquid Glass specular top crease line
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(w * 0.05f, frontTop + h * 0.025f),
                    size = Size(w * 0.90f, h * 0.032f),
                    cornerRadius = CornerRadius(r * 0.4f, r * 0.4f)
                )
            }
        }
    }
}

/**
 * iPhone-style product/item visual tile: renders the photo in a crisp iOS squircle if available,
 * otherwise renders a vibrant category-hashed iOS squircle icon with rounded SF-style glyph.
 */
@Composable
fun IosProductIcon(
    photoBase64: String,
    productName: String,
    category: String = "",
    size: Dp = 56.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(photoBase64) {
        OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)?.asImageBitmap()
    }
    val cornerRadius = (size.value * 0.26f).dp
    val shape = RoundedCornerShape(cornerRadius)

    if (imageBitmap != null) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = iosGlassBorderStroke(width = 1.dp),
            shadowElevation = if (size >= 64.dp) 4.dp else 2.dp,
            modifier = modifier
                .size(size)
                .clip(shape)
                .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = bi("Photo of $productName", "$productName की फ़ोटो"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val (topColor, bottomColor) = remember(category, productName) {
            IosPalette.gradientForKey(category.ifBlank { productName })
        }
        val glyph = remember(productName, category) {
            IosPalette.roundedIconForItem(productName, category)
        }
        IosSquircleIconBadge(
            icon = glyph,
            contentDescription = productName,
            size = size,
            topColor = topColor,
            bottomColor = bottomColor,
            modifier = modifier.let { base ->
                if (onClick != null) base.clip(shape).clickable(onClick = onClick) else base
            }
        )
    }
}
