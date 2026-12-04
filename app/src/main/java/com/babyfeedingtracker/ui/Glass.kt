package com.babyfeedingtracker.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.babyfeedingtracker.data.BackgroundImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** True when the glassmorphism theme is active. */
val LocalGlass = compositionLocalOf { false }

@Composable
fun scaffoldColor(): Color =
    if (LocalGlass.current) Color.Transparent else MaterialTheme.colorScheme.background

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appBarColors(): TopAppBarColors =
    if (LocalGlass.current) {
        TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    } else {
        TopAppBarDefaults.topAppBarColors()
    }

/** Colourful gradient with soft glowing blobs: gives the glass panels something to sit on. */
@Composable
fun GlassBackdrop(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val gradient = if (dark) {
        listOf(Color(0xFF14143A), Color(0xFF2B1B5A), Color(0xFF0D4F5E))
    } else {
        listOf(Color(0xFFC9DEFF), Color(0xFFE6D3FF), Color(0xFFFFDDE9))
    }
    val blobs = if (dark) {
        listOf(Color(0xFF7C4DFF), Color(0xFF00B8D4), Color(0xFFFF4081))
    } else {
        listOf(Color(0xFF8AB4FF), Color(0xFFFFA8D0), Color(0xFFA5F3E3))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(gradient))
            .drawBehind {
                fun blob(color: Color, cx: Float, cy: Float, radius: Float) {
                    val center = Offset(size.width * cx, size.height * cy)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(color.copy(alpha = 0.55f), Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
                blob(blobs[0], 0.15f, 0.15f, size.width * 0.8f)
                blob(blobs[1], 0.90f, 0.45f, size.width * 0.7f)
                blob(blobs[2], 0.20f, 0.90f, size.width * 0.75f)
            }
    ) { content() }
}

/**
 * Card used everywhere. Standard theme: a normal Material card in [containerColor].
 * Glass theme: translucent frosted panel (light sheen, tint, thin bright border).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!LocalGlass.current) {
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                content = content
            )
        } else {
            Card(
                modifier = modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                content = content
            )
        }
        return
    }

    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(24.dp)
    val sheen = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.16f else 0.60f),
            Color.White.copy(alpha = if (dark) 0.04f else 0.25f)
        )
    )
    val edge = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.10f))
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(sheen)
            .background(containerColor.copy(alpha = 0.22f))
            .border(1.dp, edge, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

/** Loads the saved background photo off the main thread. Returns null when none is set. */
@Composable
fun rememberBackgroundBitmap(stamp: Long): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, stamp) {
        value = if (stamp == 0L) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = BackgroundImage.file(context)
                if (file.exists()) BitmapFactory.decodeFile(file.path)?.asImageBitmap() else null
            }
        }
    }
    return bitmap
}
