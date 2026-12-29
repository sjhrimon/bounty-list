package com.sjhrimon.bountylist

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

val Wood = Color(0xFFEBD6B0); val WoodEdge = Color(0xFF8A6237); val WoodText = Color(0xFF57462F); val RedEdge = Color(0xFF7E2219)
val Indigo = Color(0xFF273C64); val Bamboo = Color(0xFF486643); val Gold = Color(0xFFD9A93F); val BookPage = Color(0xFFF3E6CB); val White = Color.White; val Washi = Color(0xFFFBF5E6)

/** Each section has its own colour of the koi background. */
enum class Sec(val art: Int, val accent: Color, val tab: Color) {
    Bounties(R.drawable.bg_red, Red, Red), Todo(R.drawable.bg_green, Bamboo, Bamboo), Academic(R.drawable.bg_indigo, Indigo, Color(0xFF36507F)),
    Money(R.drawable.bg_gold, Color(0xFF8F6A24), Gold), More(R.drawable.bg_grey, Color(0xFF635E58), Color(0xFF635E58))
}
val LocalSec = staticCompositionLocalOf { Sec.Bounties }

/** The user's own background picture. It stays on the phone. */
object OwnArt {
    var image by mutableStateOf<ImageBitmap?>(null); private set
    private fun file(ctx: Context) = File(ctx.filesDir, "background.jpg")
    private fun read(src: ImageDecoder.Source, width: Int): Bitmap = ImageDecoder.decodeBitmap(src) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        if (info.size.width > width) d.setTargetSize(width, maxOf(1, info.size.height * width / info.size.width))
    }
    fun load(ctx: Context) { if (image == null && file(ctx).exists()) image = try { read(ImageDecoder.createSource(file(ctx)), 1080).asImageBitmap() } catch (e: Exception) { null } }
    fun set(ctx: Context, uri: Uri): Boolean = try {
        val b = read(ImageDecoder.createSource(ctx.contentResolver, uri), 1080)
        file(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        image = b.asImageBitmap(); BoardWidget.refresh(ctx); true
    } catch (e: Exception) { false }
    fun clear(ctx: Context) { file(ctx).delete(); image = null; BoardWidget.refresh(ctx) }
    fun forBoard(ctx: Context): Bitmap? = if (!file(ctx).exists()) null else try { read(ImageDecoder.createSource(file(ctx)), 420) } catch (e: Exception) { null }
}

@Composable fun Backdrop(sec: Sec, content: @Composable BoxScope.() -> Unit) = Box(Modifier.fillMaxSize().background(Ink)) {
    val own = OwnArt.image
    if (own != null) Image(own, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Image(painterResource(sec.art), null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
    content()
    // Keeps the clock readable when boxes scroll under it.
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Ink.copy(alpha = .85f), Ink.copy(alpha = .45f)))).windowInsetsTopHeight(WindowInsets.statusBars))
}

/** Hand-made paper with stepped corners and a thin inner line. */
private fun paperPath(l: Float, t: Float, r: Float, b: Float, c: Float) = Path().apply {
    moveTo(l + c, t); lineTo(r - c, t); lineTo(r - c, t + c); lineTo(r, t + c); lineTo(r, b - c); lineTo(r - c, b - c); lineTo(r - c, b)
    lineTo(l + c, b); lineTo(l + c, b - c); lineTo(l, b - c); lineTo(l, t + c); lineTo(l + c, t + c); close()
}
fun Modifier.washi(accent: Color) = drawBehind {
    val u = density; val w = size.width; val h = size.height
    drawPath(paperPath(0f, 0f, w, h, 6 * u), Washi); drawPath(paperPath(u, u, w - u, h - u, 6 * u), accent, style = Stroke(2 * u))
    drawPath(paperPath(5 * u, 5 * u, w - 5 * u, h - 5 * u, 6 * u), accent.copy(alpha = .4f), style = Stroke(u))
}

/** Kakejiku: a small hanging scroll that carries the page name. */
@Composable fun Plate(title: String, sub: String = "", size: Int = 26, modifier: Modifier = Modifier) { val accent = LocalSec.current.accent
    Column(modifier.padding(top = 15.dp).drawBehind {
        val u = density; val w = this.size.width; val h = this.size.height; val cord = Gold
        drawLine(cord, Offset(w / 2, -14 * u), Offset(13 * u, 4 * u), 2 * u); drawLine(cord, Offset(w / 2, -14 * u), Offset(w - 13 * u, 4 * u), 2 * u); drawCircle(cord, 4 * u, Offset(w / 2, -13 * u))
        drawRect(Washi, Offset(6 * u, 5 * u), Size(w - 12 * u, h - 10 * u))
        // brocade edges
        listOf(6 * u, w - 13 * u).forEach { drawRect(accent, Offset(it, 5 * u), Size(7 * u, h - 10 * u)) }
        listOf(14.5f * u, w - 14.5f * u).forEach { drawLine(Gold, Offset(it, 5 * u), Offset(it, h - 5 * u), 1.4f * u) }
        // rollers with gold ends
        listOf(0f, h - 9 * u).forEach { y -> drawRoundRect(Gold, Offset(0f, y + u), Size(w, 7 * u), CornerRadius(3 * u)); drawRoundRect(Color(0xFF5B2A1A), Offset(5 * u, y), Size(w - 10 * u, 9 * u), CornerRadius(3 * u)) }
    }.padding(24.dp, 14.dp)) { Title(title, size, Ink); if (sub.isNotEmpty()) T(sub, 14, 700, WoodText) }
}

/** Small paper banner with a cut end, for headings between boxes. */
@Composable fun Tag(text: String, size: Int = 15, left: Boolean = false) { val accent = LocalSec.current.accent
    Box(Modifier.drawBehind {
        val u = density; val w = this.size.width; val h = this.size.height; val n = 8 * u
        val p = Path().apply { if (left) { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(0f, h); lineTo(n, h / 2) } else { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w - n, h / 2); lineTo(w, h); lineTo(0f, h) }; close() }
        drawPath(p, Washi); drawPath(p, Gold, style = Stroke(1.6f * u)); val x = if (left) w - 5 * u else 5 * u; drawLine(accent, Offset(x, 0f), Offset(x, h), 3 * u)
    }.padding(if (left) 16.dp else 13.dp, 5.dp, if (left) 13.dp else 17.dp, 5.dp)) { T(text, size, 900, Ink) }
}

/** Short message on hand-made paper. */
@Composable fun Note(click: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().washi(LocalSec.current.accent).then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(18.dp, 14.dp), content = body)

@Composable fun RoundBtn(label: String, size: Dp, click: () -> Unit, draw: DrawScope.() -> Unit) =
    Box(Modifier.size(size).clip(CircleShape).background(LocalSec.current.accent).border(3.dp, Washi, CircleShape).clickable(role = Role.Button, onClick = click).semantics { contentDescription = label }, Alignment.Center) { Canvas(Modifier.size(size * .36f), draw) }
@Composable fun CloseBtn(click: () -> Unit) = RoundBtn("Close", 48.dp, click) { val w = 3.2f * density; val s = this.size.width; drawLine(Slip, Offset(0f, 0f), Offset(s, s), w, StrokeCap.Round); drawLine(Slip, Offset(s, 0f), Offset(0f, s), w, StrokeCap.Round) }
@Composable fun RefreshBtn(click: () -> Unit) = RoundBtn("Refresh", 52.dp, click) {
    // Two arrows chasing each other in a circle.
    val w = 2.8f * density; val r = this.size.width / 2; val c = center
    listOf(0f, 180f).forEach { turn ->
        drawArc(Slip, turn + 20f, 118f, false, style = Stroke(w, cap = StrokeCap.Round))
        val end = Math.toRadians((turn + 142f).toDouble()); val x = c.x + r * cos(end).toFloat(); val y = c.y + r * sin(end).toFloat()
        val dx = -sin(end).toFloat(); val dy = cos(end).toFloat(); val k = 5.5f * density
        drawPath(Path().apply { moveTo(x + dx * k * 1.1f, y + dy * k * 1.1f); lineTo(x + dy * k, y - dx * k); lineTo(x - dy * k, y + dx * k); close() }, Slip)
    }
}

/** Small bin. Whatever it deletes is always confirmed first. */
@Composable fun Bin(label: String, color: Color, modifier: Modifier = Modifier, click: () -> Unit) =
    Box(modifier.size(40.dp, 44.dp).clickable(role = Role.Button, onClick = click).semantics { contentDescription = "Delete: $label" }, Alignment.Center) {
        Canvas(Modifier.size(17.dp, 20.dp)) {
            val u = density; val w = this.size.width; val h = this.size.height; val s = 1.9f * u
            drawLine(color, Offset(0f, 4 * u), Offset(w, 4 * u), s, StrokeCap.Round); drawLine(color, Offset(w * .33f, u), Offset(w * .67f, u), s, StrokeCap.Round)
            drawPath(Path().apply { moveTo(2 * u, 4 * u); lineTo(3.2f * u, h - u); lineTo(w - 3.2f * u, h - u); lineTo(w - 2 * u, 4 * u) }, color, style = Stroke(s, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            listOf(.4f, .6f).forEach { drawLine(color, Offset(w * it, 8 * u), Offset(w * it, h - 5 * u), 1.4f * u, StrokeCap.Round) }
        }
    }

/** One popup for every delete, so nothing disappears by accident. */
class Confirm(val title: String, val text: String, val yes: String, val action: () -> Unit)
fun names(l: List<String>) = l.take(5).joinToString(", ") + (if (l.size > 5) " and ${l.size - 5} more" else "")
fun askDelete(title: String, text: String, yes: String = "Delete", action: () -> Unit) { Nav.confirm = Confirm(title, text, yes, action) }
@Composable fun ConfirmPopup() { Nav.confirm?.let { c -> Ask(c.title, c.text, c.yes, close = { Nav.confirm = null }) { Nav.confirm = null; c.action() } } }

@Composable fun Refresh() { val ctx = androidx.compose.ui.platform.LocalContext.current
    RefreshBtn { Reminders.wake(ctx); Nav.now = java.time.LocalDateTime.now(); Nav.notify = Reminders.allowed(ctx); android.widget.Toast.makeText(ctx, "Up to date", android.widget.Toast.LENGTH_SHORT).show() }
}

/** Section heading that scrolls with the page; the koi shows above it. */
@Composable fun Heading(title: String, sub: String, right: @Composable () -> Unit = {}) =
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 92.dp, bottom = 14.dp), Arrangement.SpaceBetween, Alignment.Bottom) { Plate(title, sub, modifier = Modifier.weight(1f, false)); Spacer(Modifier.width(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { right() } }

@Composable fun RoundAdd(label: String, click: () -> Unit) =
    Box(Modifier.size(58.dp).clip(CircleShape).background(LocalSec.current.accent).border(3.dp, Slip, CircleShape).clickable(role = Role.Button, onClick = click).semantics { contentDescription = label }, Alignment.Center) {
        Canvas(Modifier.size(20.dp)) { val w = 3.4.dp.toPx(); val s = size.width; drawLine(Slip, Offset(s / 2, 0f), Offset(s / 2, s), w, StrokeCap.Round); drawLine(Slip, Offset(0f, s / 2), Offset(s, s / 2), w, StrokeCap.Round) }
    }

@Composable fun Section(sec: Sec, gap: Dp = 9.dp, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(Nav.scroll[sec.ordinal]).padding(start = 16.dp, end = 16.dp, bottom = 20.dp), Arrangement.spacedBy(gap), content = content)

/** A form or detail page: a sheet of paper over the koi. */
@Composable fun Page(title: String, close: () -> Unit, footer: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) = Backdrop(LocalSec.current) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp, 14.dp, 12.dp, 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Plate(title, size = 22, modifier = Modifier.weight(1f, false)); Spacer(Modifier.width(10.dp)); CloseBtn(close)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Column(Modifier.weight(1f, false).clip(RoundedCornerShape(8.dp)).background(Paper)) {
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(14.dp), content = body)
                if (footer != null) Box(Modifier.padding(16.dp, 4.dp, 16.dp, 14.dp)) { footer() }
            }
        }
    }
}

// ---- drawings ----
@Composable fun KindIcon(kind: String, size: Dp, color: Color, modifier: Modifier = Modifier) = Image(painterResource(when (kind) {
    "Quiz" -> R.drawable.k_quiz; "Assignment" -> R.drawable.k_assignment; "Mid" -> R.drawable.k_mid; "Final" -> R.drawable.k_final; "Presentation" -> R.drawable.k_presentation
    "Report" -> R.drawable.k_report; "Thesis" -> R.drawable.k_thesis; "Birthday" -> R.drawable.k_birthday; else -> R.drawable.k_personal
}), kind, modifier.size(size), colorFilter = ColorFilter.tint(color))

/** Kosatsu: a roofed wooden notice board. */
fun Modifier.noticeBoard(high: Boolean) = drawBehind {
    val w = size.width; val h = size.height; val u = density
    val face = if (high) Red else Wood; val edge = if (high) RedEdge else WoodEdge; val post = Color(0xFF4A3018)
    drawRect(post, Offset(20 * u, 12 * u), Size(9 * u, h - 12 * u)); drawRect(post, Offset(w - 29 * u, 12 * u), Size(9 * u, h - 12 * u))
    val at = Offset(7 * u, 15 * u); val s = Size(w - 14 * u, h - 23 * u)
    drawRoundRect(face, at, s, CornerRadius(3 * u))
    var y = at.y + 13 * u
    while (y < at.y + s.height - 6 * u) { val p = Path().apply { moveTo(at.x, y); cubicTo(w * .25f, y - 5 * u, w * .4f, y + 6 * u, w * .62f, y); quadraticTo(w * .85f, y - 5 * u, at.x + s.width, y + 2 * u) }; drawPath(p, edge.copy(alpha = .22f), style = Stroke(u)); y += 15 * u }
    drawRoundRect(edge, at, s, CornerRadius(3 * u), Stroke(2.4f * u))
    drawPath(Path().apply { moveTo(0f, 18 * u); quadraticTo(w * .28f, 12 * u, w * .5f, 0f); quadraticTo(w * .72f, 12 * u, w, 18 * u); lineTo(w - 6 * u, 24 * u); quadraticTo(w * .72f, 19 * u, w * .5f, 9 * u); quadraticTo(w * .28f, 19 * u, 6 * u, 24 * u); close() }, Ink)
}

/** Bamboo pole that the wish papers hang from. */
@Composable fun Pole() = Canvas(Modifier.fillMaxWidth().height(30.dp)) {
    val u = density; val w = size.width; val dark = Color(0xFF4E5F2A)
    fun leaf(x: Float, r: Float) { val p = Path().apply { moveTo(x, 14 * u); val a = Math.toRadians(r.toDouble()); val ex = x + 38 * u * cos(a).toFloat(); val ey = 14 * u + 38 * u * sin(a).toFloat(); val nx = -sin(a).toFloat() * 9 * u; val ny = cos(a).toFloat() * 9 * u
        quadraticTo((x + ex) / 2 + nx, (14 * u + ey) / 2 + ny, ex, ey); quadraticTo((x + ex) / 2 - nx, (14 * u + ey) / 2 - ny, x, 14 * u) }; drawPath(p, Color(0xFF2F4A2A)) }
    leaf(w * .8f, -22f); leaf(w * .83f, 20f); leaf(w * .12f, 202f); leaf(w * .5f, -158f)
    drawRoundRect(Color(0xFFA9B665), Offset(-10 * u, 9 * u), Size(w + 20 * u, 13 * u), CornerRadius(6 * u)); drawRoundRect(dark, Offset(-10 * u, 9 * u), Size(w + 20 * u, 13 * u), CornerRadius(6 * u), Stroke(2 * u))
    listOf(.17f, .42f, .67f, .92f).forEach { drawLine(dark, Offset(w * it, 9 * u), Offset(w * it, 22 * u), 3.4f * u) }
}

/** Makimono: a scroll with two rollers. */
fun Modifier.scrollPaper() = drawBehind {
    val u = density; val w = size.width; val h = size.height
    drawRect(Slip, Offset(7 * u, 5 * u), Size(w - 14 * u, h - 10 * u))
    listOf(6 * u, h - 6 * u).forEach { drawLine(Gold, Offset(7 * u, it), Offset(w - 7 * u, it), 2 * u) }
    listOf(1 * u, w - 14 * u).forEach { drawRoundRect(Indigo, Offset(it, u), Size(13 * u, h - 2 * u), CornerRadius(5 * u)); drawRoundRect(Gold, Offset(it, u), Size(13 * u, h - 2 * u), CornerRadius(5 * u), Stroke(2 * u)) }
}

@Composable fun Pagoda(floors: Int, modifier: Modifier = Modifier) = Canvas(modifier.size(58.dp, 96.dp).semantics { contentDescription = "$floors of 5 parts have marks" }) {
    val u = size.width / 58f; val c = 29 * u
    drawLine(Indigo, Offset(c, u), Offset(c, 14 * u), 3 * u); drawLine(Indigo, Offset(4 * u, 94 * u), Offset(54 * u, 94 * u), 3 * u)
    for (i in 0 until 5) {
        val k = 4 - i; val y = (16 + k * 15) * u; val hw = (11 + k * 3.4f) * u; val on = i < floors
        val at = Offset(c - hw * .62f, y + 4 * u); val s = Size(hw * 1.24f, 11 * u)
        if (on) drawRect(Color(0xFFE9C46A), at, s); drawRect(Indigo, at, s, style = Stroke(1.5f * u))
        val r = Path().apply { moveTo(c - hw - 5 * u, y + 4 * u); quadraticTo(c - hw * .6f, y + 2 * u, c - hw * .4f, y - 3 * u); lineTo(c + hw * .4f, y - 3 * u); quadraticTo(c + hw * .6f, y + 2 * u, c + hw + 5 * u, y + 4 * u); close() }
        drawPath(r, if (on) Red else Color(0xFFCFC9BC)); drawPath(r, Indigo, style = Stroke(1.5f * u))
    }
}

/** Shoji: a paper sliding door. */
fun Modifier.shoji(today: Boolean) = drawBehind {
    val u = density; val w = size.width; val h = size.height
    drawRect(Color(0xFFF8F1DE)); val l = Color(0xFFB89B72)
    for (i in 1..4) drawLine(l, Offset(w * i / 5, 0f), Offset(w * i / 5, h), 1.8f * u)
    var y = 38 * u; while (y < h) { drawLine(l, Offset(0f, y), Offset(w, y), 1.8f * u); y += 38 * u }
    drawRect(if (today) Red else Color(0xFF5B3E22), Offset(3 * u, 3 * u), Size(w - 6 * u, h - 6 * u), style = Stroke(6 * u))
}

/** Koban: an old oval gold coin. */
fun Modifier.koban(gold: Boolean) = drawBehind {
    val u = density; val r = CornerRadius(size.height / 2); val edge = if (gold) Color(0xFF7A5716) else RedEdge
    drawRoundRect(if (gold) Color(0xFFE3B64E) else Red, cornerRadius = r)
    drawRoundRect(edge, Offset(2 * u, 2 * u), Size(size.width - 4 * u, size.height - 4 * u), r, Stroke(4 * u))
    drawRoundRect(edge, Offset(9 * u, 9 * u), Size(size.width - 18 * u, size.height - 18 * u), r, Stroke(1.4f * u))
    val dash = PathEffect.dashPathEffect(floatArrayOf(3 * u, 5 * u))
    listOf(.22f, .78f).forEach { drawLine(edge, Offset(size.width * .2f, size.height * it), Offset(size.width * .8f, size.height * it), 1.4f * u, pathEffect = dash) }
}

/** Daifukucho: a page of a stitched account book. */
fun Modifier.bookPage() = clip(RoundedCornerShape(2.dp, 8.dp, 8.dp, 2.dp)).background(BookPage).drawBehind {
    val u = density; val x = 22 * u; drawLine(Red, Offset(x, 0f), Offset(x, size.height), 2.4f * u)
    var y = 14 * u; while (y < size.height) { drawLine(Red, Offset(0f, y), Offset(x, y), 2.4f * u); drawCircle(Ink, 2.5f * u, Offset(x, y)); y += 34 * u }
}

/** Noren: a shop curtain. */
fun Modifier.noren(color: Color) = drawBehind {
    val u = density; val w = size.width; val h = size.height; val l = 5 * u; val r = w - 5 * u; val a = l + (r - l) / 3; val b = l + (r - l) * 2 / 3
    drawRect(Color(0xFF5B3E22), Offset(0f, 3 * u), Size(w, 8 * u)); val top = 10 * u; val bot = h - 6 * u; val slit = h - 34 * u
    drawPath(Path().apply { moveTo(l, top); lineTo(r, top); lineTo(r, bot); quadraticTo((b + r) / 2, bot - 5 * u, b + 1.5f * u, bot); lineTo(b, slit); lineTo(b - 1.5f * u, bot); quadraticTo((a + b) / 2, bot + 5 * u, a + 1.5f * u, bot); lineTo(a, slit); lineTo(a - 1.5f * u, bot); quadraticTo((l + a) / 2, bot - 5 * u, l, bot); close() }, color)
    for (i in 0 until 7) drawRect(color, Offset(l + 3 * u + (r - l - 13 * u) * i / 6, 0f), Size(7 * u, 12 * u))
}

/** Taiko: a big drum seen from the front. */
fun DrawScope.taiko() {
    val r = size.minDimension / 2; val c = center
    drawCircle(Color(0xFF5B2A1A), r, c); drawCircle(Ink, r - r * .02f, c, style = Stroke(r * .035f)); drawCircle(BookPage, r * .78f, c); drawCircle(Ink, r * .78f, c, style = Stroke(r * .03f))
    for (i in 0 until 24) { val a = i / 24f * 2 * Math.PI.toFloat(); drawCircle(Gold, r * .035f, Offset(c.x + cos(a) * r * .88f, c.y + sin(a) * r * .88f)) }
}
