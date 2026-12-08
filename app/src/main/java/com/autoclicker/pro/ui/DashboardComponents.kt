package com.autoclicker.pro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFF0D0F12)
    val Surface = Color(0xFF16191E)
    val SurfaceVariant = Color(0xFF1E2229)
    val BorderStrokeColor = Color(0xFF2A303A)
    val Primary = Color(0xFFFF5500)
    val OnPrimary = Color(0xFFFFFFFF)
    val Danger = Color(0xFFE53935)
    val Success = Color(0xFF00C853)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF8E95A2)

    val LightBackground = Color(0xFFF4F4F0)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEAEAE4)
    val LightBorder = Color(0xFFD4D4CC)
    val LightTextPrimary = Color(0xFF111315)
    val LightTextSecondary = Color(0xFF5C626D)
}

data class ThemeColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val primary: Color,
    val onPrimary: Color,
    val danger: Color,
    val success: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val DarkThemeColors = ThemeColors(
    background = Palette.Background,
    surface = Palette.Surface,
    surfaceVariant = Palette.SurfaceVariant,
    border = Palette.BorderStrokeColor,
    primary = Palette.Primary,
    onPrimary = Palette.OnPrimary,
    danger = Palette.Danger,
    success = Palette.Success,
    textPrimary = Palette.TextPrimary,
    textSecondary = Palette.TextSecondary
)

val LightThemeColors = ThemeColors(
    background = Palette.LightBackground,
    surface = Palette.LightSurface,
    surfaceVariant = Palette.LightSurfaceVariant,
    border = Palette.LightBorder,
    primary = Palette.Primary,
    onPrimary = Palette.OnPrimary,
    danger = Palette.Danger,
    success = Palette.Success,
    textPrimary = Palette.LightTextPrimary,
    textSecondary = Palette.LightTextSecondary
)

val LocalAppColors = androidx.compose.runtime.staticCompositionLocalOf { DarkThemeColors }

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp)),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                color = c.textPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = (-0.3).sp
            )
            content()
        }
    }
}

@Composable
fun NumberField(
    label: String,
    value: Long,
    min: Long = 1L,
    max: Long = Long.MAX_VALUE,
    unit: String = "",
    onChange: (Long) -> Unit
) {
    val c = LocalAppColors.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = c.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.SansSerif, modifier = Modifier.weight(1f))
            if (unit.isNotEmpty()) Text(unit, color = c.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(c.surfaceVariant)
                .border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(12)
                    text = digits
                    val v = digits.toLongOrNull() ?: min
                    onChange(v.coerceIn(min, max))
                },
                textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = c.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.SansSerif, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onPrimary,
                checkedTrackColor = c.primary,
                uncheckedThumbColor = c.textSecondary,
                uncheckedTrackColor = c.surfaceVariant,
                checkedBorderColor = c.primary,
                uncheckedBorderColor = c.border
            )
        )
    }
}

@Composable
fun PillButton(text: String, color: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) color else color.copy(alpha = 0.4f))
            .border(BorderStroke(1.dp, c.border.copy(alpha = 0.6f)), RoundedCornerShape(8.dp))
            .let { if (enabled) it.clickable { onClick() } else it }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif, letterSpacing = (-0.3).sp)
    }
}

@Composable
fun MonoText(text: String, color: Color, sizeSp: Int = 12, modifier: Modifier = Modifier) {
    Text(text, color = color, style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum", fontSize = sizeSp.sp), modifier = modifier)
}
