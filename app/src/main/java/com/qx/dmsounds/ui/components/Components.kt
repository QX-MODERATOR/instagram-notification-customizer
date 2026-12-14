package com.qx.dmsounds.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qx.dmsounds.ui.theme.Brand
import kotlin.math.abs

/** Page background: ink with a soft gradient glow at the top. */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brand.Bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Brand.Violet.copy(alpha = .28f), Color.Transparent),
                        center = Offset(size.width * .15f, 0f),
                        radius = size.width * .9f,
                    ),
                    radius = size.width * .9f,
                    center = Offset(size.width * .15f, 0f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Brand.Pink.copy(alpha = .16f), Color.Transparent),
                        center = Offset(size.width, size.height * .12f),
                        radius = size.width * .7f,
                    ),
                    radius = size.width * .7f,
                    center = Offset(size.width, size.height * .12f),
                )
            },
        content = content,
    )
}

/** Top bar for inner screens: round back button, title, actions. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Brand.SurfaceHigh),
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Brand.Text) }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** Rounded surface card with a hairline border. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brand.Surface)
            .then(if (highlighted) Modifier.background(Brand.GradientSoft) else Modifier)
            .border(1.dp, if (highlighted) Brand.Pink.copy(alpha = .45f) else Brand.Outline, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.TextMuted, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun Muted(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Brand.TextMuted,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = modifier, textAlign = textAlign)
}

/** Primary action: gradient pill. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier
            .height(54.dp)
            .clip(CircleShape)
            .background(if (enabled) Brand.Gradient else Brush.linearGradient(listOf(Brand.SurfaceHigher, Brand.SurfaceHigher)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (enabled) Color.White else Brand.TextFaint
        if (icon != null) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tint, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
    }
}

/** Secondary action: tonal pill. */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = Brand.Text,
    enabled: Boolean = true,
) {
    Row(
        modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(Brand.SurfaceHigh)
            .border(1.dp, Brand.Outline, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp)
            .alpha(if (enabled) 1f else .4f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

/** Circle avatar with a gradient ring and initials (or a group glyph). */
@Composable
fun Avatar(name: String, isGroup: Boolean = false, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val colors = Brand.AvatarGradients[abs(name.lowercase().hashCode()) % Brand.AvatarGradients.size]
    Box(
        modifier.size(size).clip(CircleShape).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size - 4.dp).clip(CircleShape).background(Brand.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(size - 8.dp).clip(CircleShape).background(Brush.linearGradient(colors.map { it.copy(alpha = .85f) })),
                contentAlignment = Alignment.Center,
            ) {
                if (isGroup) {
                    Icon(Icons.Rounded.Groups, null, tint = Color.White, modifier = Modifier.size(size * .45f))
                } else {
                    Text(
                        initials(name),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * .36f).sp,
                    )
                }
            }
        }
    }
}

private fun initials(name: String): String {
    val parts = name.trim().split(Regex("[\\s._]+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

/** Small rounded status chip, optionally with a pulsing dot. */
@Composable
fun StatusPill(text: String, color: Color, pulsing: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = .14f))
            .border(1.dp, color.copy(alpha = .35f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulseDot(color, pulsing)
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun PulseDot(color: Color, pulsing: Boolean) {
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "p")
    Canvas(Modifier.size(10.dp)) {
        if (pulsing) drawCircle(color.copy(alpha = (1f - p) * .5f), radius = size.minDimension / 2 * (1f + p))
        drawCircle(color, radius = size.minDimension / 2 * .7f)
    }
}

/** Pill showing a sound name. */
@Composable
fun SoundChip(name: String?, modifier: Modifier = Modifier) {
    val missing = name == null
    Row(
        modifier
            .clip(CircleShape)
            .background(if (missing) Brand.Red.copy(alpha = .12f) else Brand.Pink.copy(alpha = .14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = if (missing) Brand.Red else Brand.Pink, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            name ?: "No sound",
            style = MaterialTheme.typography.labelMedium,
            color = if (missing) Brand.Red else Brand.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Gradient-tinted rounded icon tile. */
@Composable
fun IconTile(icon: ImageVector, tint: Color = Brand.Pink, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = .15f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * .5f)) }
}

@Composable
fun BrandSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Brand.Pink,
            checkedBorderColor = Brand.Pink,
            uncheckedThumbColor = Brand.TextMuted,
            uncheckedTrackColor = Brand.SurfaceHigher,
            uncheckedBorderColor = Brand.Outline,
        ),
    )
}

@Composable
fun SettingRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, tint: Color = Brand.VioletLight, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.TextMuted)
        }
        BrandSwitch(checked, onChange)
    }
}

@Composable
fun ActionRow(icon: ImageVector, title: String, subtitle: String?, tint: Color = Brand.VioletLight, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.TextMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.TextFaint)
    }
}

/** Expanding sound-wave rings: the app's motif, used in heroes and empty states. */
@Composable
fun SoundWaves(modifier: Modifier = Modifier, rings: Int = 3, color: Color = Brand.Pink) {
    val t = rememberInfiniteTransition(label = "waves")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "w")
    Canvas(modifier) {
        val maxR = size.minDimension / 2
        repeat(rings) { i ->
            val f = (p + i.toFloat() / rings) % 1f
            drawCircle(
                color = color.copy(alpha = (1f - f) * .55f),
                radius = maxR * (.35f + .65f * f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

/** Big glowing gradient disc with an icon, sitting on sound waves. */
@Composable
fun HeroIcon(icon: ImageVector, size: Dp = 112.dp) {
    Box(Modifier.size(size * 2), contentAlignment = Alignment.Center) {
        SoundWaves(Modifier.fillMaxSize())
        Box(
            Modifier.size(size).clip(CircleShape).background(Brand.Gradient),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * .45f)) }
    }
}

/** Animated equaliser bars, shown while a sound previews. */
@Composable
fun EqualizerBars(modifier: Modifier = Modifier, bars: Int = 5, color: Color = Brand.Pink) {
    val t = rememberInfiniteTransition(label = "eq")
    val heights = (0 until bars).map { i ->
        t.animateFloat(
            initialValue = .2f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(380 + i * 90, easing = LinearEasing), RepeatMode.Reverse),
            label = "bar$i",
        )
    }
    Row(modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEach { h ->
            Box(Modifier.width(4.dp).fillMaxHeight(h.value).clip(CircleShape).background(color))
        }
    }
}

/** Pill-shaped filled text field. */
@Composable
fun PillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Brand.TextFaint) },
        leadingIcon = leading?.let { { Icon(it, null, tint = Brand.TextMuted) } },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Brand.SurfaceHigh,
            unfocusedContainerColor = Brand.SurfaceHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Brand.Pink,
            focusedTextColor = Brand.Text,
            unfocusedTextColor = Brand.Text,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Selectable pill used for filters. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Brand.Gradient else Brush.linearGradient(listOf(Brand.SurfaceHigh, Brand.SurfaceHigh)))
            .border(1.dp, if (selected) Color.Transparent else Brand.Outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else Brand.TextMuted)
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Outline))
}

/** Fades content out under the status bar, so scrolled text never collides with the clock. */
@Composable
fun BoxScope.StatusBarScrim() {
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Brush.verticalGradient(listOf(Brand.Bg, Brand.Bg.copy(alpha = .85f)))),
    )
}
