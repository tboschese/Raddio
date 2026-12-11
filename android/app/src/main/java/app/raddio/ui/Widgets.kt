package app.raddio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Phase
import app.raddio.core.model.Station
import app.raddio.core.model.UiLang
import app.raddio.core.util.countryName
import app.raddio.core.util.formatSnapshotDate
import app.raddio.core.util.initials
import app.raddio.core.util.sourceLabel
import app.raddio.playback.PlaybackUi
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

fun formatCount(value: Int, lang: UiLang = UiLang.PT): String {
    val locale = if (lang == UiLang.EN) Locale.US else Locale.forLanguageTag("pt-BR")
    return NumberFormat.getIntegerInstance(locale).format(value)
}

fun coverColors(name: String): Pair<Color, Color> = CoverColors[abs(name.hashCode()) % CoverColors.size]

@Composable
fun StationCover(station: Station, modifier: Modifier = Modifier.size(48.dp)) {
    val (bg, fg) = coverColors(station.name)
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(8.dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(station.name),
            color = fg,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            fontSize = if (maxWidth < 64.dp) 16.sp else 42.sp,
        )
    }
}

@Composable
fun StationRow(
    station: Station,
    ranked: Boolean,
    position: Int,
    preferred: GenreKey?,
    playback: PlaybackUi,
    saved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onHeart: () -> Unit,
) {
    val text = LocalText.current
    val active = playback.station?.id == station.id && playback.phase != Phase.Idle
    val playLabel = when {
        playback.station?.id == station.id && playback.phase == Phase.Connecting -> text.cancelNamed(station.name)
        playback.station?.id == station.id && (playback.phase == Phase.Playing || playback.phase == Phase.Buffering) -> text.pauseNamed(station.name)
        playback.station?.id == station.id && playback.phase == Phase.Error -> text.retryNamed(station.name)
        else -> text.playNamed(station.name)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ranked) {
            Text(
                position.toString().padStart(2, '0'),
                modifier = Modifier.width(28.dp),
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            )
        }
        Box(Modifier.semantics { contentDescription = text.detailsNamed(station.name) }.clickable(role = Role.Button, onClick = onOpen)) {
            StationCover(station)
        }
        Column(
            Modifier.weight(1f).padding(horizontal = 10.dp).clickable(onClick = onOpen),
        ) {
            Text(
                station.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
                color = if (active) Lime else Cream,
            )
            Text(
                station.subtitle(preferred, countryName(station.countryCode, lang = text.lang), text.lang),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Muted,
                fontSize = 13.sp,
            )
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(48.dp).semantics { contentDescription = playLabel }) {
            val playing = playback.station?.id == station.id && (playback.phase == Phase.Playing || playback.phase == Phase.Buffering)
            Icon(
                if (playing) Icons.Rounded.Pause else if (playback.station?.id == station.id && playback.phase == Phase.Error) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (active) Lime else Cream,
            )
        }
        IconButton(
            onClick = onHeart,
            modifier = Modifier.size(48.dp).semantics {
                contentDescription = if (saved) text.removeNamed(station.name) else text.addNamed(station.name)
            },
        ) {
            Icon(
                if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = if (saved) Lime else Cream,
            )
        }
    }
}

@Composable
fun SourceFoot(page: CatalogPage, snapshotDate: String) {
    val text = LocalText.current
    Text(
        sourceLabel(page, formatSnapshotDate(snapshotDate, text.lang), text.lang),
        color = Muted,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
fun EmptyBlock(title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp).border(1.dp, Line, RoundedCornerShape(14.dp)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(body, color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        if (action != null && onAction != null) {
            Text(
                action,
                color = Ink,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 14.dp).clip(CircleShape).background(Lime).clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun OfflineBanner(visible: Boolean) {
    if (!visible) return
    Text(
        LocalText.current.offline,
        color = PurpleInk,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(10.dp)).background(Lime).padding(10.dp),
    )
}

@Composable
fun FilterButton(label: String, value: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Panel).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp).semantics {
            contentDescription = "$label: $value"
        },
    ) {
        Text(label, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
    }
}

@Composable
fun ChoiceDialog(title: String, options: List<Pair<String, String>>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (id, label) ->
                    Text(
                        label,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPick(id) }.padding(vertical = 10.dp, horizontal = 4.dp),
                    )
                }
            }
        },
        confirmButton = {},
    )
}
