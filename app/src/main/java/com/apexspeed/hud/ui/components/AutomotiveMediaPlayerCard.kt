package com.apexspeed.hud.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.media.MediaPlayerUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily

private val MediaCardBg = Color(0xE6080B12)
private val MediaCardBorder = Color(0xFF1E2636)
private val MediaDividerColor = Color(0xFF1C2333)
private val MediaButtonBg = Color(0xFF111622)
private val MediaButtonBorder = Color(0xFF222C40)

/**
 * Large, driver-friendly OLED automotive music player widget.
 * Controls any music player (AURA, Spotify, YT Music, etc.) via AudioManager media keys,
 * reflects real-time playback status, and opens AURA or the selected default player in 1 tap.
 */
@Composable
fun AutomotiveMediaPlayerCard(
    mediaState: MediaPlayerUiState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            LandscapeMediaCard(
                mediaState = mediaState,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onOpenPlayer = onOpenPlayer
            )
        } else {
            PortraitMediaCard(
                mediaState = mediaState,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onOpenPlayer = onOpenPlayer
            )
        }
    }
}

@Composable
private fun PortraitMediaCard(
    mediaState: MediaPlayerUiState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MediaCardBg)
            .border(1.dp, MediaCardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top row: 56.dp Audio Icon Tile + Status + Dedicated Open App / AURA button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AudioStatusTile(
                isPlaying = mediaState.isPlaying,
                size = 56.dp,
                onClick = onOpenPlayer
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenPlayer() },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = mediaState.displayTitle,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        color = Color.White
                    )
                )
                Text(
                    text = mediaState.displaySubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 10.sp,
                        color = if (mediaState.isPlaying) ApexColors.IceBlue else ApexColors.MutedText
                    )
                )
            }

            OpenPlayerAppButton(
                label = mediaState.openButtonLabel,
                height = 44.dp,
                onClick = onOpenPlayer
            )
        }

        HorizontalDivider(color = MediaDividerColor, thickness = 1.dp)

        // Bottom row: Big, driving-friendly playback buttons (Play/Pause >= 56.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportSkipButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Faixa anterior",
                onClick = onPrevious,
                width = 58.dp,
                height = 48.dp
            )

            TransportPlayPauseButton(
                isPlaying = mediaState.isPlaying,
                onClick = onPlayPause,
                width = 76.dp,
                height = 56.dp
            )

            TransportSkipButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Próxima faixa",
                onClick = onNext,
                width = 58.dp,
                height = 48.dp
            )
        }
    }
}

@Composable
private fun LandscapeMediaCard(
    mediaState: MediaPlayerUiState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MediaCardBg)
            .border(1.dp, MediaCardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AudioStatusTile(
            isPlaying = mediaState.isPlaying,
            size = 56.dp,
            onClick = onOpenPlayer
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onOpenPlayer() },
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = mediaState.displayTitle,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
                style = TextStyle(
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = Color.White
                )
            )
            Text(
                text = mediaState.displaySubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 10.sp,
                    color = if (mediaState.isPlaying) ApexColors.IceBlue else ApexColors.MutedText
                )
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportSkipButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Faixa anterior",
                onClick = onPrevious,
                width = 48.dp,
                height = 48.dp
            )

            TransportPlayPauseButton(
                isPlaying = mediaState.isPlaying,
                onClick = onPlayPause,
                width = 58.dp,
                height = 56.dp
            )

            TransportSkipButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Próxima faixa",
                onClick = onNext,
                width = 48.dp,
                height = 48.dp
            )
        }

        Spacer(
            modifier = Modifier
                .width(1.dp)
                .height(34.dp)
                .background(MediaDividerColor)
        )

        OpenPlayerAppButton(
            label = mediaState.openButtonLabel,
            height = 48.dp,
            onClick = onOpenPlayer
        )
    }
}

@Composable
private fun AudioStatusTile(
    isPlaying: Boolean,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPlaying) Color(0xFF131D2D) else Color(0xFF101521))
            .border(
                width = 1.dp,
                color = if (isPlaying) ApexColors.IceBlue.copy(alpha = 0.45f) else MediaCardBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = if (isPlaying) ApexColors.IceBlue else ApexColors.MutedText,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun TransportSkipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    width: Dp,
    height: Dp
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(MediaButtonBg)
            .border(1.dp, MediaButtonBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun TransportPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    width: Dp,
    height: Dp
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isPlaying) Color(0xFF182436) else Color(0xFF141C2B))
            .border(
                width = 1.dp,
                color = if (isPlaying) ApexColors.IceBlue.copy(alpha = 0.55f) else Color(0xFF2C3850),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
            tint = Color.White,
            modifier = Modifier.size(32.dp)
        )
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(ApexColors.IceBlue)
            )
        }
    }
}

@Composable
private fun OpenPlayerAppButton(
    label: String,
    height: Dp,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF111827))
            .border(1.dp, Color(0xFF26334A), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Abrir $label",
            tint = ApexColors.IceBlue,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
                color = Color.White
            )
        )
    }
}
