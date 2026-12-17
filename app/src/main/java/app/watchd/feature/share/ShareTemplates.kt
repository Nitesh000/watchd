@file:Suppress("MagicNumber") // Templates are visual designs: their sizes, angles and colors are the design.

package app.watchd.feature.share

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols

/** Strings and numbers a template shows, already localised by the screen. */
data class ShareText(
    val title: String,
    val kicker: String,
    val year: String?,
    val meta: String,
    val genres: List<String>,
    val rating: String?,
    val ratingValue: Double?,
    val tagline: String?,
    val credit: String?,
    val date: String,
    val statLines: List<Pair<String, String>>,
    val brand: String,
    val labels: ShareLabels,
)

class ShareLabels(val admitOne: String, val date: String, val score: String, val total: String, val play: String)

class ShareImages(val poster: Bitmap?, val backdrop: Bitmap?, val accent: Color)

enum class ShareTemplate {
    Hero,
    Minimal,
    Ticket,
    Polaroid,
    Magazine,
    Neon,
    Split,
    Stats,
    Vhs,
    Receipt,
    Glass,
    BigRating,
}

@Composable
fun ShareCard(template: ShareTemplate, text: ShareText, images: ShareImages, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        when (template) {
            ShareTemplate.Hero -> Hero(text, images)
            ShareTemplate.Minimal -> Minimal(text, images)
            ShareTemplate.Ticket -> Ticket(text, images)
            ShareTemplate.Polaroid -> Polaroid(text, images)
            ShareTemplate.Magazine -> Magazine(text, images)
            ShareTemplate.Neon -> Neon(text, images)
            ShareTemplate.Split -> Split(text, images)
            ShareTemplate.Stats -> Stats(text, images)
            ShareTemplate.Vhs -> Vhs(text, images)
            ShareTemplate.Receipt -> Receipt(text, images)
            ShareTemplate.Glass -> Glass(text, images)
            ShareTemplate.BigRating -> BigRating(text, images)
        }
    }
}

// --- Building blocks -------------------------------------------------------------------------

@Composable
private fun Picture(bitmap: Bitmap?, modifier: Modifier = Modifier, fallback: Color = Color(0xFF2A2A2E)) {
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Box(modifier.background(fallback))
    }
}

@Composable
private fun Poster(images: ShareImages, modifier: Modifier = Modifier, corner: Int = 12) {
    Picture(images.poster, modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(corner.dp)))
}

@Composable
private fun Brand(text: ShareText, color: Color, modifier: Modifier = Modifier) {
    Text(
        text.brand,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        modifier = modifier,
    )
}

/** Five star icons for a 0–10 rating, rounded to the nearest half star. */
@Composable
private fun Stars(value: Double?, color: Color, size: Int = 16) {
    if (value == null) return
    val halves = (value.coerceIn(0.0, MAX_RATING) + HALF_STEP_ROUNDING).toInt()
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(STAR_COUNT) { i ->
            val icon = when {
                halves >= (i + 1) * 2 -> Symbols.StarFilled
                halves == i * 2 + 1 -> TagSymbols.StarHalf
                else -> Symbols.Star
            }
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size.dp))
        }
    }
}

private const val STAR_COUNT = 5
private const val MAX_RATING = 10.0
private const val HALF_STEP_ROUNDING = 0.5

@Composable
private fun BoxScope.Scrim(from: Float = 0.35f) {
    Box(
        Modifier.matchParentSize().background(
            Brush.verticalGradient(from to Color.Transparent, 1f to Color(0xE6000000)),
        ),
    )
}

private fun Modifier.ticketHoles(color: Color) = drawBehind {
    val r = 14.dp.toPx()
    drawCircle(color, r, Offset(0f, size.height * 0.7f))
    drawCircle(color, r, Offset(size.width, size.height * 0.7f))
    drawLine(
        Color(0x55000000),
        Offset(r * 1.4f, size.height * 0.7f),
        Offset(size.width - r * 1.4f, size.height * 0.7f),
        strokeWidth = 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
    )
}

// --- Templates -------------------------------------------------------------------------------

@Composable
private fun Hero(text: ShareText, images: ShareImages) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Picture(images.backdrop ?: images.poster, Modifier.matchParentSize().blur(24.dp))
        Box(Modifier.matchParentSize().background(Color(0x99000000)))
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text.kicker.uppercase(),
                color = images.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(16.dp))
            Poster(images, Modifier.fillMaxWidth(0.62f), corner = 16)
            Spacer(Modifier.height(20.dp))
            Text(
                text.title,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 3,
            )
            Text(text.meta, color = Color(0xCCFFFFFF), fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Stars(text.ratingValue, images.accent, 20)
        }
        Brand(text, Color(0xB3FFFFFF), Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

@Composable
private fun Minimal(text: ShareText, images: ShareImages) {
    Column(Modifier.fillMaxSize().background(Color(0xFFF6F2EA)).padding(32.dp)) {
        Text(text.kicker, color = Color(0xFF8A7F6E), fontSize = 13.sp, fontStyle = FontStyle.Italic)
        Spacer(Modifier.weight(1f))
        Poster(images, Modifier.fillMaxWidth(0.55f), corner = 4)
        Spacer(Modifier.height(28.dp))
        Text(
            text.title,
            color = Color(0xFF1D1B18),
            fontSize = 34.sp,
            fontFamily = FontFamily.Serif,
            lineHeight = 38.sp,
            maxLines = 3,
        )
        Spacer(Modifier.height(8.dp))
        Text(listOfNotNull(text.year, text.credit).joinToString(" · "), color = Color(0xFF5E574C), fontSize = 14.sp)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text.date, color = Color(0xFF8A7F6E), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Brand(text, Color(0xFF1D1B18))
        }
    }
}

@Composable
private fun Ticket(text: ShareText, images: ShareImages) {
    val bg = Color(0xFF14213D)
    Box(Modifier.fillMaxSize().background(bg).padding(28.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().clip(
                RoundedCornerShape(18.dp),
            ).background(Color(0xFFFFF4DC)).ticketHoles(bg).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text.labels.admitOne.uppercase(),
                color = Color(0xFFB23A48),
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                letterSpacing = 4.sp,
            )
            Spacer(Modifier.height(12.dp))
            Picture(
                images.backdrop ?: images.poster,
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text.title,
                color = Color(0xFF14213D),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Text(text.meta, color = Color(0xFF4A4E69), fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(36.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text.labels.date.uppercase(),
                        color = Color(0xFF9A8C98),
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                    )
                    Text(text.date, color = Color(0xFF14213D), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text.labels.score.uppercase(),
                        color = Color(0xFF9A8C98),
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                    )
                    Text(text.rating ?: "–", color = Color(0xFF14213D), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Brand(text, Color(0x99FFFFFF), Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Polaroid(text: ShareText, images: ShareImages) {
    Box(Modifier.fillMaxSize().background(Color(0xFFD9C8B4)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth(
                0.78f,
            ).rotate(-4f).background(Color.White).padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Picture(images.poster, Modifier.fillMaxWidth().aspectRatio(0.8f))
            Spacer(Modifier.height(14.dp))
            Text(
                text.title,
                color = Color(0xFF2B2B2B),
                fontSize = 24.sp,
                fontFamily = FontFamily.Cursive,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Text(text.date, color = Color(0xFF7A7A7A), fontSize = 14.sp, fontFamily = FontFamily.Cursive)
        }
        Brand(text, Color(0x995A4632), Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
    }
}

@Composable
private fun Magazine(text: ShareText, images: ShareImages) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Picture(images.poster ?: images.backdrop, Modifier.matchParentSize())
        Scrim(0.45f)
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text.brand,
                    color = Color.White,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp,
                )
                Spacer(Modifier.weight(1f))
                Text(text.date, color = Color.White, fontSize = 11.sp)
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(images.accent))
            Spacer(Modifier.weight(1f))
            Text(
                text.kicker.uppercase(),
                color = images.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
            Text(
                text.title,
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 42.sp,
                maxLines = 3,
            )
            text.tagline?.let {
                Text("“$it”", color = Color(0xDDFFFFFF), fontSize = 15.sp, fontStyle = FontStyle.Italic, maxLines = 2)
            }
            Spacer(Modifier.height(8.dp))
            Text(text.meta, color = Color(0xCCFFFFFF), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Neon(text: ShareText, images: ShareImages) {
    val pink = Color(0xFFFF4FD8)
    val cyan = Color(0xFF3CF2FF)
    val glow = TextStyle(shadow = Shadow(pink, blurRadius = 24f))
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0221)).padding(28.dp)) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Poster(
                images,
                Modifier.fillMaxWidth(0.55f).border(2.dp, cyan, RoundedCornerShape(14.dp)).padding(4.dp),
                corner = 10,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text.kicker.uppercase(),
                color = cyan,
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                style = TextStyle(shadow = Shadow(cyan, blurRadius = 16f)),
            )
            Text(
                text.title,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = glow,
                maxLines = 3,
            )
            Spacer(Modifier.height(8.dp))
            Text(text.meta, color = pink, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Brand(text, cyan, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Split(text: ShareText, images: ShareImages) {
    Column(Modifier.fillMaxSize().background(images.accent)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Picture(images.backdrop ?: images.poster, Modifier.matchParentSize())
        }
        Column(Modifier.fillMaxWidth().weight(1f).padding(28.dp)) {
            Text(text.kicker, color = Color(0xCC000000), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text.title,
                color = Color.Black,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 36.sp,
                maxLines = 3,
            )
            Spacer(Modifier.height(10.dp))
            Text(text.genres.joinToString(" / "), color = Color(0xB3000000), fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text.rating ?: "",
                    color = Color.Black,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Brand(text, Color.Black)
            }
        }
    }
}

@Composable
private fun Stats(text: ShareText, images: ShareImages) {
    Column(Modifier.fillMaxSize().background(Color(0xFF101418)).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Poster(images, Modifier.width(96.dp), corner = 10)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(text.kicker, color = images.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 3)
                Text(text.year.orEmpty(), color = Color(0x99FFFFFF), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        text.statLines.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (value, label) ->
                    Column(
                        Modifier.weight(
                            1f,
                        ).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1C232B)).padding(16.dp),
                    ) {
                        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        Text(label, color = Color(0x99FFFFFF), fontSize = 12.sp)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.weight(1f))
        Row {
            Text(text.date, color = Color(0x66FFFFFF), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Brand(text, Color(0x99FFFFFF))
        }
    }
}

@Composable
private fun Vhs(text: ShareText, images: ShareImages) {
    val stripes = listOf(Color(0xFFFF6B35), Color(0xFFF7C59F), Color(0xFF2EC4B6), Color(0xFF9B5DE5))
    Box(Modifier.fillMaxSize().background(Color(0xFF1A1A1A))) {
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(70.dp)) {
            stripes.forEach { Box(Modifier.fillMaxWidth().weight(1f).background(it)) }
        }
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 94.dp, top = 32.dp, bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Symbols.PlayArrowFilled,
                    contentDescription = null,
                    tint = Color(0xFF2EC4B6),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    " " + text.labels.play.uppercase(),
                    color = Color(0xFF2EC4B6),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                )
            }
            Text(text.date, color = Color(0xFFF7C59F), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Poster(images, Modifier.fillMaxWidth(), corner = 2)
            Spacer(Modifier.height(18.dp))
            Text(
                text.title.uppercase(),
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
            )
            Text(text.meta, color = Color(0xFFAAAAAA), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Brand(text, Color(0xFFF7C59F))
        }
    }
}

@Composable
private fun Receipt(text: ShareText, images: ShareImages) {
    val ink = Color(0xFF222222)
    val mono = FontFamily.Monospace
    Box(Modifier.fillMaxSize().background(Color(0xFFCFD8DC)).padding(28.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().background(Color(0xFFFFFEF8)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text.brand, color = ink, fontFamily = mono, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(text.date, color = ink, fontFamily = mono, fontSize = 12.sp)
            Text("-".repeat(28), color = ink, fontFamily = mono, fontSize = 12.sp, maxLines = 1)
            Picture(images.poster, Modifier.size(90.dp, 135.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                text.title.uppercase(),
                color = ink,
                fontFamily = mono,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(8.dp))
            text.statLines.forEach { (value, label) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        label.uppercase(),
                        color = ink,
                        fontFamily = mono,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(value, color = ink, fontFamily = mono, fontSize = 12.sp)
                }
            }
            Text("-".repeat(28), color = ink, fontFamily = mono, fontSize = 12.sp, maxLines = 1)
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text.labels.total.uppercase(),
                    color = ink,
                    fontFamily = mono,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                val receiptRating = text.rating
                if (receiptRating != null) {
                    Text(receiptRating, color = ink, fontFamily = mono, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Symbols.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(text.kicker.uppercase(), color = ink, fontFamily = mono, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Glass(text: ShareText, images: ShareImages) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(images.accent, Color(0xFF1B1B3A))))) {
        Picture(images.backdrop ?: images.poster, Modifier.matchParentSize().blur(40.dp), fallback = Color.Transparent)
        Box(Modifier.matchParentSize().background(Color(0x33000000)))
        Column(
            Modifier.align(Alignment.Center).fillMaxWidth().padding(28.dp)
                .clip(
                    RoundedCornerShape(28.dp),
                ).background(Color(0x40FFFFFF)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Poster(images, Modifier.fillMaxWidth(0.6f), corner = 18)
            Spacer(Modifier.height(16.dp))
            Text(
                text.title,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
            )
            Text(text.kicker, color = Color(0xDDFFFFFF), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                text.genres.forEach {
                    Text(
                        it,
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.clip(
                            CircleShape,
                        ).background(Color(0x33FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Brand(text, Color(0xCCFFFFFF), Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

@Composable
private fun BigRating(text: ShareText, images: ShareImages) {
    Box(Modifier.fillMaxSize().background(Color(0xFFFFD23F)).padding(28.dp)) {
        Column(Modifier.fillMaxSize()) {
            Text(text.kicker, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            val bigRating = text.rating
            if (bigRating != null) {
                Text(
                    bigRating,
                    color = Color.Black,
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 120.sp,
                )
            } else {
                Icon(Symbols.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(120.dp))
            }
            Text(
                text.title,
                color = Color.Black,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 32.sp,
                maxLines = 3,
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Poster(images, Modifier.width(88.dp), corner = 8)
                Spacer(Modifier.weight(1f))
                Brand(text, Color.Black)
            }
        }
    }
}
