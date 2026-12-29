package com.sjhrimon.bountylist

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val Ink = Color(0xFF1E1B1A); val Paper = Color(0xFFE4E0D8); val Slip = Color(0xFFF4F1EA)
val Red = Color(0xFFC43D30); val RedText = Color(0xFFA33024); val Grey = Color(0xFF575150); val Line = Color(0xFFD0CBC2)
val Dela = FontFamily(Font(R.font.dela))
val Zen = FontFamily(Font(R.font.zen_500, FontWeight.W500), Font(R.font.zen_700, FontWeight.W700), Font(R.font.zen_900, FontWeight.W900))

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
fun dayText(d: LocalDate): String = if (d.year == LocalDate.now().year) d.format(DAY) else d.format(DAY) + " " + d.year
fun timeText(t: LocalTime): String = t.format(TIME)
fun minText(m: Int) = timeText(LocalTime.of(m / 60, m % 60))
fun num(v: Double): String = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
fun dueText(due: LocalDateTime, birthday: Boolean = false): String {
    val today = LocalDate.now(); val days = ChronoUnit.DAYS.between(today, due.toLocalDate()).toInt()
    if (birthday) return when (days) { 0 -> "Birthday today"; 1 -> "Birthday tomorrow"; else -> if (days < 0) "Birthday was ${dayText(due.toLocalDate())}" else "Birthday ${dayText(due.toLocalDate())}" }
    val t = timeText(due.toLocalTime())
    return when {
        days < -1 -> "Late by ${-days} days"
        days == -1 -> "Late by 1 day"
        days == 0 -> if (due.isBefore(LocalDateTime.now())) "Late, was due $t" else "Today $t"
        days == 1 -> "Tomorrow $t"
        else -> "${dayText(due.toLocalDate())}, $t"
    }
}

@Composable fun T(
    text: String, size: Int = 16, w: Int = 700, color: Color = Ink, modifier: Modifier = Modifier, font: FontFamily = Zen,
    max: Int = Int.MAX_VALUE, align: TextAlign = TextAlign.Start, strike: Boolean = false,
) = BasicText(text, modifier, TextStyle(color = color, fontSize = size.sp, fontWeight = FontWeight(w), fontFamily = font, textAlign = align,
    lineHeight = (size * 1.28f).sp, textDecoration = if (strike) TextDecoration.LineThrough else null), maxLines = max, overflow = TextOverflow.Ellipsis)

@Composable fun Title(text: String, size: Int = 27, color: Color = Ink, modifier: Modifier = Modifier) = T(text, size, 400, color, modifier, Dela)

@Composable fun Btn(text: String, bg: Color = Ink, fg: Color = Slip, modifier: Modifier = Modifier, h: Dp = 56.dp, size: Int = 17, border: Color? = null, on: Boolean = true, click: () -> Unit) {
    val s = RoundedCornerShape(15.dp)
    Box(modifier.heightIn(min = h).clip(s).background(if (on) bg else Line)
        .then(if (border != null) Modifier.border(BorderStroke(2.dp, border), s) else Modifier)
        .clickable(enabled = on, role = Role.Button, onClick = click).padding(horizontal = 12.dp, vertical = 8.dp), Alignment.Center) {
        T(text, size, 900, if (on) fg else Grey, align = TextAlign.Center)
    }
}

@Composable fun Chip(text: String, on: Boolean, color: Color = Ink, modifier: Modifier = Modifier, click: () -> Unit) =
    Box(modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) color else Slip).clickable(role = Role.Button, onClick = click)
        .semantics { selectedState(on) }.padding(horizontal = 13.dp, vertical = 8.dp), Alignment.Center) { T(text, 15, 700, if (on) Slip else Ink, align = TextAlign.Center) }

private fun androidx.compose.ui.semantics.SemanticsPropertyReceiver.selectedState(on: Boolean) { this[androidx.compose.ui.semantics.SemanticsProperties.Selected] = on }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Chips(items: List<String>, picked: (String) -> Boolean, color: Color = Ink, click: (String) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { Chip(it, picked(it), color) { click(it) } } }

@Composable fun Field(label: String, value: String, hint: String = "", lines: Int = 1, number: Boolean = false, modifier: Modifier = Modifier, change: (String) -> Unit) =
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        T(label, 15, 900)
        BasicTextField(value, change, Modifier.fillMaxWidth().semantics { contentDescription = label }, textStyle = TextStyle(color = Ink, fontSize = 17.sp, fontWeight = FontWeight.W700, fontFamily = Zen),
            singleLine = lines == 1, minLines = lines, cursorBrush = SolidColor(Red),
            keyboardOptions = KeyboardOptions(capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences, keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(Slip).border(2.dp, Ink, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 13.dp)) {
                    if (value.isEmpty()) T(hint, 16, 500, Grey); inner()
                }
            })
    }

@Composable fun Pick(label: String, value: String, modifier: Modifier = Modifier, click: () -> Unit) =
    Column(modifier.heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).background(Slip).clickable(role = Role.Button, onClick = click).padding(14.dp, 9.dp)) { T(label, 13, 700, Grey); T(value, 16, 900) }

@Composable fun Card(modifier: Modifier = Modifier, bg: Color = Slip, click: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(16.dp, 12.dp), content = body)

@Composable fun IconBtn(label: String, plus: Boolean, bg: Color = Color.Transparent, click: () -> Unit) =
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable(role = Role.Button, onClick = click).semantics { contentDescription = label }, Alignment.Center) {
        Canvas(Modifier.size(19.dp)) {
            val w = 3.4.dp.toPx(); val s = size.width
            if (plus) { drawLine(Slip, Offset(s / 2, 0f), Offset(s / 2, s), w, StrokeCap.Round); drawLine(Slip, Offset(0f, s / 2), Offset(s, s / 2), w, StrokeCap.Round) }
            else { drawLine(Slip, Offset(0f, 0f), Offset(s, s), w, StrokeCap.Round); drawLine(Slip, Offset(s, 0f), Offset(0f, s), w, StrokeCap.Round) }
        }
    }

/** A page with a dark title bar and a close button. */
@Composable fun Page(title: String, close: () -> Unit, footer: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(Paper)) {
        Row(Modifier.fillMaxWidth().background(Ink).padding(20.dp, 10.dp, 8.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Title(title, 23, Slip, Modifier.weight(1f)); IconBtn("Close", false, click = close)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp, 16.dp), Arrangement.spacedBy(14.dp), content = body)
        if (footer != null) Box(Modifier.padding(18.dp, 6.dp, 18.dp, 16.dp)) { footer() }
    }

@Composable fun Ask(title: String, text: String, yes: String, no: String = "Cancel", close: () -> Unit, extra: @Composable ColumnScope.() -> Unit = {}, ok: () -> Unit) =
    Dialog(close) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Paper).padding(20.dp), Arrangement.spacedBy(12.dp)) {
            Title(title, 20); if (text.isNotEmpty()) T(text, 16, 500); extra()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(no, Color.Transparent, Ink, Modifier.weight(1f), 50.dp, 16, Ink, click = close); Btn(yes, Red, Slip, Modifier.weight(1f), 50.dp, 16, click = ok)
            }
        }
    }

fun pickDate(ctx: Context, d: LocalDate, ok: (LocalDate) -> Unit) = DatePickerDialog(ctx, { _, y, m, day -> ok(LocalDate.of(y, m + 1, day)) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
fun pickTime(ctx: Context, min: Int, ok: (Int) -> Unit) = TimePickerDialog(ctx, { _, h, m -> ok(h * 60 + m) }, min / 60, min % 60, false).show()
