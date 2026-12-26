package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val Primary = Color(0xFF0E7C6B)
    val PrimaryDark = Color(0xFF0A5C50)
    val PrimarySoft = Color(0xFFE6F4F1)
    val Background = Color(0xFFF5F7F6)
    val Surface = Color.White
    val Border = Color(0xFFE1E6E4)
    val TextPrimary = Color(0xFF17211E)
    val TextSecondary = Color(0xFF5E6B67)
    val Danger = Color(0xFFC0392B)
    val DangerSoft = Color(0xFFFDECEA)
    val Warning = Color(0xFFB7791F)
    val WarningSoft = Color(0xFFFFF6E0)
    val Blue = Color(0xFF2563EB)
    val BlueSoft = Color(0xFFEAF0FE)
    val Purple = Color(0xFF7C3AED)
}

private val scheme = lightColorScheme(
    primary = Palette.Primary,
    onPrimary = Color.White,
    primaryContainer = Palette.PrimarySoft,
    onPrimaryContainer = Palette.PrimaryDark,
    secondary = Palette.PrimaryDark,
    background = Palette.Background,
    surface = Palette.Surface,
    onSurface = Palette.TextPrimary,
    onBackground = Palette.TextPrimary,
    error = Palette.Danger,
    outline = Palette.Border
)

@Composable
fun PresenzeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.TextPrimary)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = Palette.TextSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
fun PanelCard(
    modifier: Modifier = Modifier,
    padding: Int = 16,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Palette.Surface,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Palette.Border)
    ) {
        Box(modifier = Modifier.padding(padding.dp)) { content() }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = Palette.TextPrimary,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = Palette.Primary),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) { Text(text, fontSize = 13.sp, color = Palette.TextPrimary) }
}

@Composable
fun DangerButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) { Text(text, fontSize = 13.sp, color = Palette.Danger) }
}

@Composable
fun LinkButton(text: String, color: Color = Palette.Primary, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(text, color = if (enabled) color else Palette.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isError: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        isError = isError,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
    )
}

@Composable
fun IdDropdown(
    label: String,
    selectedId: String?,
    options: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedId }?.second ?: "—"
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = Palette.TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    selectedLabel,
                    fontSize = 13.sp,
                    color = Palette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text("▾", fontSize = 12.sp, color = Palette.TextSecondary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (id, text) ->
                    DropdownMenuItem(
                        text = { Text(text, fontSize = 13.sp) },
                        onClick = { onSelect(id); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
fun StringDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = Palette.TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(selected, fontSize = 13.sp, color = Palette.TextPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                Text("▾", fontSize = 12.sp, color = Palette.TextSecondary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option, fontSize = 13.sp) },
                        onClick = { onSelect(option); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = Palette.TextSecondary)
        Text(value, fontSize = 13.sp, color = Palette.TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun KpiCard(label: String, value: String, hint: String? = null, accent: Color = Palette.Primary, modifier: Modifier = Modifier) {
    PanelCard(modifier = modifier) {
        Column {
            Text(label, fontSize = 12.sp, color = Palette.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accent)
            if (hint != null) {
                Spacer(Modifier.height(4.dp))
                Text(hint, fontSize = 11.sp, color = Palette.TextSecondary)
            }
        }
    }
}

@Composable
fun Badge(text: String, color: Color = Palette.Primary, background: Color = Palette.PrimarySoft) {
    Surface(color = background, shape = RoundedCornerShape(6.dp)) {
        Text(
            text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, color = Palette.TextSecondary)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                message,
                fontSize = 13.sp,
                color = Palette.TextPrimary,
                modifier = Modifier.heightInMax(420).verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            if (destructive) DangerButton(confirmText, onConfirm) else PrimaryButton(confirmText, onConfirm)
        },
        dismissButton = { SecondaryButton("Annulla", onDismiss) }
    )
}

@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    width: Int = 620,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.width(width.dp),
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightInMax(560).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) { content() }
        },
        confirmButton = { PrimaryButton(confirmText, onConfirm, enabled = confirmEnabled) },
        dismissButton = { SecondaryButton("Annulla", onDismiss) }
    )
}

fun Modifier.heightInMax(maxDp: Int): Modifier = this.heightIn(max = maxDp.dp)

@Composable
fun StatusBanner(message: String, isError: Boolean, onDismiss: () -> Unit) {
    val bg = if (isError) Palette.DangerSoft else Palette.PrimarySoft
    val fg = if (isError) Palette.Danger else Palette.PrimaryDark
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .background(bg, RoundedCornerShape(8.dp))
            .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, fontSize = 13.sp, color = fg, modifier = Modifier.weight(1f))
        Text("✕", fontSize = 14.sp, color = fg, modifier = Modifier.clickable { onDismiss() }.padding(start = 12.dp))
    }
}

@Composable
fun TableHeaderRow(columns: List<Pair<String, Float>>) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Palette.Background, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        columns.forEach { (title, weight) ->
            Text(
                title.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Palette.TextSecondary,
                modifier = Modifier.weight(weight)
            )
        }
    }
}

@Composable
fun TableRow(columns: List<Pair<String, Float>>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        columns.forEach { (value, weight) ->
            Text(
                value,
                fontSize = 12.sp,
                color = Palette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(weight).padding(end = 6.dp)
            )
        }
    }
}

fun String.toDoubleOrZero(): Double = replace(",", ".").trim().toDoubleOrNull() ?: 0.0
fun String.toIntOrZero(): Int = trim().toIntOrNull() ?: 0

fun statusBadgeColors(status: com.presenzepro.pc.core.MembershipStatus): Pair<Color, Color> = when (status) {
    com.presenzepro.pc.core.MembershipStatus.active -> Palette.Primary to Palette.PrimarySoft
    com.presenzepro.pc.core.MembershipStatus.expiring -> Palette.Warning to Palette.WarningSoft
    com.presenzepro.pc.core.MembershipStatus.exhausted,
    com.presenzepro.pc.core.MembershipStatus.expired,
    com.presenzepro.pc.core.MembershipStatus.cancelled -> Palette.Danger to Palette.DangerSoft
    com.presenzepro.pc.core.MembershipStatus.suspended -> Palette.Blue to Palette.BlueSoft
}

@Composable
fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Palette.Primary else Palette.Surface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Palette.Primary else Palette.Border),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text,
            color = if (selected) Color.White else Palette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
