package com.swagat.arise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.Game

/** Text styles. Headings are wide-tracked, like the System's windows. */
object T {
    val head = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 2.5.sp, color = C.Ink)
    val label = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.6.sp, color = C.Glow)
    val body = TextStyle(fontSize = 15.sp, color = C.Ink, lineHeight = 21.sp)
    val dim = TextStyle(fontSize = 13.sp, color = C.Dim, lineHeight = 18.sp)
    val num = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = C.Ink)
}

@Composable
fun SysBackground(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF0E2C62), Color.Transparent),
                    center = Offset(900f, -100f),
                    radius = 1400f,
                )
            )
    ) { content() }
}

/** The floating blue System window with corner brackets. */
@Composable
fun SysWindow(
    modifier: Modifier = Modifier,
    title: String? = null,
    accent: Color = C.Glow,
    red: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val edge = if (red) C.Red else accent
    val fill = if (red) listOf(Color(0xD9500A16), Color(0xF0140308)) else listOf(Color(0xC7102A56), Color(0xEB050D1E))
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val l = 16.dp.toPx(); val w = 2.dp.toPx(); val o = 3.dp.toPx()
                drawLine(edge, Offset(-o, -o), Offset(-o + l, -o), w)
                drawLine(edge, Offset(-o, -o), Offset(-o, -o + l), w)
                drawLine(edge, Offset(size.width + o, size.height + o), Offset(size.width + o - l, size.height + o), w)
                drawLine(edge, Offset(size.width + o, size.height + o), Offset(size.width + o, size.height + o - l), w)
            }
            .border(1.dp, edge.copy(alpha = 0.55f), RectangleShape)
            .background(Brush.verticalGradient(fill))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (title != null) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(24.dp).border(1.5.dp, if (red) C.RedSoft else C.Ink, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("!", style = T.head.copy(letterSpacing = 0.sp, color = if (red) C.RedSoft else C.Ink)) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = T.head.copy(color = if (red) C.RedSoft else C.Ink))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(edge.copy(alpha = 0.25f)))
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

enum class Kind { Primary, Normal, Done, Danger }

@Composable
fun SysButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: Kind = Kind.Primary,
    enabled: Boolean = true,
    minWidth: Int = 0,
) {
    val (bg, edge, fg) = when (kind) {
        Kind.Primary -> Triple(Brush.verticalGradient(listOf(Color(0xFF1F6FFF), C.DeepBlue)), C.Glow, Color.White)
        Kind.Normal -> Triple(Brush.verticalGradient(listOf(Color(0x381E5AAA), Color(0x381E5AAA))), C.Glow.copy(alpha = .5f), C.Ink)
        Kind.Done -> Triple(Brush.verticalGradient(listOf(Color(0x145DFFC8), Color(0x145DFFC8))), C.Ok, C.Ok)
        Kind.Danger -> Triple(Brush.verticalGradient(listOf(Color(0x24FF3D52), Color(0x24FF3D52))), C.Red, Color.White)
    }
    Box(
        modifier
            .heightIn(min = 48.dp)
            .widthIn(min = minWidth.dp)
            .border(1.dp, if (enabled) edge else C.Dim.copy(alpha = .3f), RectangleShape)
            .background(if (enabled) bg else Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x14FFFFFF))))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.8.sp, color = if (enabled) fg else C.Dim),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SysChip(text: String, selected: Boolean, onClick: () -> Unit, color: Color = C.Glow, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .border(1.dp, if (selected) color else C.Glow.copy(alpha = .4f), RectangleShape)
            .background(if (selected) color else Color.Transparent)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 1.sp, color = if (selected) C.Bg else C.Dim),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SysField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String = "",
    number: Boolean = false,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = if (label != null) { { Text(label) } } else null,
        placeholder = { Text(hint, color = C.Dim.copy(alpha = .7f)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RectangleShape,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = C.Ink,
            unfocusedTextColor = C.Ink,
            focusedContainerColor = C.Field,
            unfocusedContainerColor = C.Field,
            focusedBorderColor = C.Glow,
            unfocusedBorderColor = C.Glow.copy(alpha = .4f),
            focusedLabelColor = C.Glow,
            unfocusedLabelColor = C.Dim,
            cursorColor = C.Glow,
        ),
    )
}

@Composable
fun Tag(text: String) {
    val c = C.area(text)
    Text(
        text,
        modifier = Modifier.border(1.dp, c, RectangleShape).padding(horizontal = 5.dp, vertical = 1.dp),
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = c),
    )
}

@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = C.Glow, height: Int = 8) {
    Box(
        modifier.fillMaxWidth().height(height.dp)
            .border(1.dp, C.Glow.copy(alpha = .3f), RectangleShape)
            .background(C.Glow.copy(alpha = .1f))
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(height.dp)
                .background(Brush.horizontalGradient(listOf(C.Blue, color)))
        )
    }
}

@Composable
fun Big(text: String, size: TextUnit = 40.sp, color: Color = C.Ink) {
    Text(
        text,
        style = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = size, letterSpacing = 1.5.sp, color = color, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "State your reason" window. Used by the Skip button in the app and on notifications. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkipReasonWindow(
    questName: String,
    onConfirm: (String) -> Unit,
    onCancel: (() -> Unit)?,
    title: String = "QUEST SKIPPED",
    cancelLabel: String = "Cancel",
    confirmLabel: String = "Confirm skip",
) {
    var picked by remember { mutableStateOf<String?>(null) }
    var other by remember { mutableStateOf("") }
    SysWindow(title = title) {
        Text(questName, style = T.body.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text("State your reason.", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Game.SKIP_REASONS.forEach { r -> SysChip(r, picked == r, { picked = r }) }
        }
        if (picked == "Other") {
            Spacer(Modifier.height(12.dp))
            SysField(other, { other = it }, label = "Your reason", hint = "Type why", singleLine = false)
        }
        if (picked == "Tired / sick" || picked == "Travel") {
            Spacer(Modifier.height(8.dp))
            Text("Counts as excused (max ${Game.EXCUSES_PER_WEEK} a week). Your streak is protected.", style = T.dim)
        }
        Spacer(Modifier.height(16.dp))
        val reason = if (picked == "Other") other.trim().let { if (it.isEmpty()) "" else "Other: $it" } else picked.orEmpty()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onCancel != null) SysButton(cancelLabel, onCancel, Modifier.weight(1f), Kind.Normal)
            SysButton(confirmLabel, { onConfirm(reason) }, Modifier.weight(1f), Kind.Danger, enabled = reason.isNotEmpty())
        }
    }
}

@Composable
fun Clickable(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.clickable(onClick = onClick)) { content() }
}
