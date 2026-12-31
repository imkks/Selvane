package app.cycleoffline.ui

import android.graphics.BitmapFactory
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.cycleoffline.data.RemotePackStore
import app.cycleoffline.health.CyclePhase
import java.io.File

/**
 * Auto-downloaded media (backgrounds + avatar loops from the R2 CDN).
 * Everything here degrades gracefully: until a file is downloaded (or if it
 * is corrupt) the drawn Moonphase Plum design shows instead — never a
 * blank or broken hero.
 */

/** Which background belongs to this moment. Period/TTC rotate the three
 *  variants by phase; pregnancy follows the trimester. */
fun backgroundIdFor(mode: Mode, phase: CyclePhase, trimester: Int): String = when (mode) {
    Mode.PREGNANCY -> "bg_get_pregnant${trimester.coerceIn(1, 3)}"
    Mode.TTC -> "bg_get_pregnant${variantFor(phase)}"
    Mode.PERIOD -> "bg_period${variantFor(phase)}"
    // No postpartum/baby art batch yet: drawn moon fallback shows until
    // the media manifest carries those backgrounds.
    Mode.POSTPARTUM, Mode.BABY -> "bg_period1"
}

/** Original generated Selvane hero art for this moment (primary hero;
 *  original backgrounds are the fallback layer). */
fun artIdFor(mode: Mode, phase: CyclePhase, trimester: Int): String = when (mode) {
    Mode.PREGNANCY -> "hero_trimester${trimester.coerceIn(1, 3)}"
    else -> when (phase) {
        CyclePhase.PERIOD, CyclePhase.LATE -> "hero_menstrual"
        CyclePhase.FOLLICULAR -> "hero_follicular"
        CyclePhase.FERTILE, CyclePhase.OVULATION -> "hero_ovulation"
        CyclePhase.LUTEAL -> "hero_luteal"
    }
}

private fun variantFor(phase: CyclePhase): Int = when (phase) {
    CyclePhase.PERIOD, CyclePhase.LUTEAL, CyclePhase.LATE -> 1
    CyclePhase.FOLLICULAR -> 2
    CyclePhase.FERTILE, CyclePhase.OVULATION -> 3
}

/** Decode a downloaded WebP downsampled; null on any failure. */
private fun decodeDownsampled(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 720) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()

@Composable
fun rememberBackgroundBitmap(id: String): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(id) {
        runCatching {
            val file = RemotePackStore.cachedBackgroundFile(context, id)
            if (!file.isFile || file.length() <= 1024L) null
            else decodeDownsampled(file.readBytes())
        }.getOrNull()
    }
}

/** Generated art: downloaded update first, then bundled APK asset. */
@Composable
fun rememberArtBitmap(id: String): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(id) {
        runCatching {
            val downloaded = RemotePackStore.cachedArtFile(context, id)
            val bytes = if (downloaded.isFile && downloaded.length() > 1024L) {
                downloaded.readBytes()
            } else {
                context.assets.open("art/$id.webp").use { it.readBytes() }
            }
            decodeDownsampled(bytes)
        }.getOrNull()
    }
}

/**
 * Home hero backdrop (unslop v0.4.6, one bright element): generated
 * Selvane art is the moment; the original downloaded background is only
 * the fallback when art is absent — never layered as a competitor. The
 * plum scrim is deep enough that ring + text sit on calm space and pass
 * contrast over the brightest part of the artwork. Renders nothing when
 * neither file exists, so the drawn design shows.
 */
@Composable
fun HeroBackground(id: String, modifier: Modifier = Modifier, artId: String? = null) {
    // Generated Selvane art is the primary hero; the original downloaded
    // background is the fallback; drawn design shows if neither exists.
    val art = if (artId != null) rememberArtBitmap(artId) else null
    val bitmap = art ?: rememberBackgroundBitmap(id)
    if (bitmap != null) {
        Box(modifier) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(palette.CardScrim.copy(alpha = if (art != null) 0.64f else 0.84f)))
        }
    }
}

const val DEFAULT_AVATAR_ID = "sienna"

/**
 * Muted looping avatar for Ask Selvane (decorative; answers are written,
 * not AI). VideoView in AndroidView — no extra dependency. Pauses/stops
 * on dispose; falls back to the drawn moon mark when not downloaded.
 */
@Composable
fun AvatarLoop(modifier: Modifier = Modifier, avatarId: String = DEFAULT_AVATAR_ID) {
    val context = LocalContext.current
    val file: File? = remember(avatarId) {
        runCatching { RemotePackStore.cachedAvatarFile(context, avatarId) }
            .getOrNull()?.takeIf { it.isFile && it.length() > 1024L }
    }
    if (file == null) {
        Box(
            modifier.clip(CircleShape).background(palette.PlumDeep),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Icon(
                SelvaneIcons.Moon,
                contentDescription = null,
                tint = roseGoldContentColor(),
                modifier = Modifier.size(24.dp),
            )
        }
        return
    }
    AndroidView(
        modifier = modifier.clip(CircleShape),
        factory = { ctx ->
            VideoView(ctx).apply {
                runCatching {
                    setVideoPath(file.absolutePath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                        start()
                    }
                    setOnErrorListener { _, _, _ -> true }
                }
            }
        },
        update = { view ->
            runCatching { if (!view.isPlaying) view.start() }
        },
    )
    DisposableEffect(file) {
        onDispose { /* VideoView stops with its window; nothing retained. */ }
    }
}
