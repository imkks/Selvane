package app.cycleoffline.data

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Auto-download (Keshav's direction, 27 Dec 2026): "offline" means nothing
 * of the user's leaves the phone — inbound content/media downloads are fine
 * and should happen automatically instead of tap-to-download.
 *
 * Privacy contract, unchanged: anonymous GETs to the static Cloudflare R2
 * CDN only. No user IDs, cookies, telemetry or health data are ever sent.
 * Honest caveat: like any download, Cloudflare sees the phone's IP address
 * and the file requested.
 *
 * Behaviour: runs once per process, in the background, after unlock +
 * onboarding, only if the Profile toggle is on (default on). Failures are
 * silent and retry next launch. Sequential downloads, never parallel.
 * Data guard: content packs (~0.5 MB) and backgrounds (~140 KB) on any
 * connection; soundscapes (~6 MB) and avatar loops (~0.5 MB) only on an
 * unmetered (Wi-Fi) connection — deferred to a later launch otherwise.
 * Tap-to-download in Wellbeing remains a manual override anytime.
 */
object AutoDownload {

    data class Plan(
        val syncContent: Boolean,
        val backgroundIds: List<String>,
        val soundscapeIds: List<String>,
        val avatarIds: List<String>,
        val artIds: List<String> = emptyList(),
    ) {
        val isEmpty: Boolean
            get() = !syncContent && backgroundIds.isEmpty() &&
                soundscapeIds.isEmpty() && avatarIds.isEmpty() && artIds.isEmpty()
    }

    /** Pure decision logic (unit-tested). */
    fun plan(
        enabled: Boolean,
        onboarded: Boolean,
        metered: Boolean,
        missingBackgroundIds: List<String>,
        missingSoundscapeIds: List<String>,
        missingAvatarIds: List<String>,
        missingArtIds: List<String> = emptyList(),
    ): Plan {
        if (!enabled || !onboarded) return Plan(false, emptyList(), emptyList(), emptyList())
        return Plan(
            syncContent = true,
            backgroundIds = missingBackgroundIds,
            soundscapeIds = if (metered) emptyList() else missingSoundscapeIds,
            avatarIds = if (metered) emptyList() else missingAvatarIds,
            artIds = missingArtIds,
        )
    }

    private val started = AtomicBoolean(false)

    /** True if the active network is metered; unknown counts as metered
     *  (defer the big files rather than spend the user's data). */
    fun isMetered(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm?.isActiveNetworkMetered ?: true
    }.getOrDefault(true)

    /**
     * Fire-and-forget entry point. Safe to call repeatedly; only the first
     * eligible call per process does work. Never throws.
     */
    suspend fun runOnce(context: Context, enabled: Boolean, onboarded: Boolean) {
        if (!enabled || !onboarded) return
        if (!started.compareAndSet(false, true)) return
        runCatching {
            withContext(Dispatchers.IO) {
                val app = context.applicationContext
                val manifest = RemotePackStore.fetchManifest(app).getOrNull()
                    ?: return@withContext // offline / CDN down: retry next launch
                val backgrounds = manifest.backgrounds.ifEmpty { RemotePackStore.defaultBackgrounds }
                val avatars = manifest.avatars.ifEmpty { RemotePackStore.defaultAvatars }
                val soundscapes = manifest.soundscapes.ifEmpty { RemotePackStore.defaultSoundscapes }
                val art = manifest.art.ifEmpty { RemotePackStore.defaultArt }
                val p = plan(
                    enabled = enabled,
                    onboarded = onboarded,
                    metered = isMetered(app),
                    missingBackgroundIds = backgrounds
                        .filter { !RemotePackStore.isMediaDownloaded(RemotePackStore.cachedBackgroundFile(app, it.id)) }
                        .map { it.id },
                    missingSoundscapeIds = soundscapes
                        .filter { !RemotePackStore.isSoundscapeDownloaded(app, it.id) }
                        .map { it.id },
                    // Bundled art counts as present; only download art the
                    // APK doesn't already carry, or a newer manifest version.
                    missingArtIds = art
                        .filter { asset ->
                            !RemotePackStore.isMediaDownloaded(RemotePackStore.cachedArtFile(app, asset.id)) &&
                                RemotePackStore.defaultArt.firstOrNull { it.id == asset.id }?.sha256 != asset.sha256
                        }
                        .map { it.id },
                    missingAvatarIds = avatars
                        .filter { !RemotePackStore.isMediaDownloaded(RemotePackStore.cachedAvatarFile(app, it.id)) }
                        .map { it.id },
                )
                if (p.syncContent) {
                    runCatching { RemotePackStore.syncBundledContentPacks(app) }
                }
                // Sequential, small first. Each failure is silent; whatever
                // is still missing retries on a later launch.
                for (id in p.backgroundIds) {
                    val asset = backgrounds.firstOrNull { it.id == id } ?: continue
                    runCatching {
                        RemotePackStore.downloadMediaAsset(
                            app, asset, RemotePackStore.cachedBackgroundFile(app, id),
                        )
                    }
                }
                for (id in p.artIds) {
                    val asset = art.firstOrNull { it.id == id } ?: continue
                    runCatching {
                        RemotePackStore.downloadMediaAsset(
                            app, asset, RemotePackStore.cachedArtFile(app, id),
                        )
                    }
                }
                for (id in p.avatarIds) {
                    val asset = avatars.firstOrNull { it.id == id } ?: continue
                    runCatching {
                        RemotePackStore.downloadMediaAsset(
                            app, asset, RemotePackStore.cachedAvatarFile(app, id),
                        )
                    }
                }
                for (id in p.soundscapeIds) {
                    val track = soundscapes.firstOrNull { it.id == id } ?: continue
                    runCatching { RemotePackStore.downloadSoundscape(app, track) }
                }
            }
        }
    }
}
