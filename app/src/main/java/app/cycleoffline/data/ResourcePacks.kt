package app.cycleoffline.data

import android.content.Context
import app.cycleoffline.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AffirmationCategory(
    val id: String,
    val category: String,
    val items: List<Affirmation>,
)

data class StorySlide(
    val title: String,
    val text: String,
)

data class ClinicalRef(
    val title: String,
    val url: String,
)

data class StoryGuide(
    val id: String,
    val title: String,
    val category: String,
    val modes: Set<String>,
    val minutes: Int,
    val popular: Boolean,
    val slides: List<StorySlide>,
    val references: List<ClinicalRef>,
)

data class PresetTodo(
    val id: String,
    val category: String,
    val title: String,
)

data class RemoteSoundscape(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val loop: Boolean,
    val durationSec: Double,
    val path: String,
    val bytes: Long,
    val sha256: String,
)

data class RemoteContentPack(
    val id: String,
    val path: String,
    val bytes: Long,
    val sha256: String,
    val description: String,
    val bundledInApk: Boolean,
)

data class RemoteMediaAsset(
    val id: String,
    val path: String,
    val bytes: Long,
    val sha256: String,
)

data class RemoteManifest(
    val schemaVersion: Int,
    val locale: String,
    val soundscapes: List<RemoteSoundscape>,
    val contentPacks: List<RemoteContentPack>,
    val backgrounds: List<RemoteMediaAsset> = emptyList(),
    val avatars: List<RemoteMediaAsset> = emptyList(),
    val art: List<RemoteMediaAsset> = emptyList(),
)

/**
 * Loads Selvane's English content packs offline from APK assets (`assets/content/`),
 * transparently preferring newer verified packs cached from Cloudflare R2 when present.
 * Every load is guarded and degrades cleanly to the built-in [Content] fallbacks.
 */
object ResourcePacks {
    @Volatile private var cachedAffirmationCategories: List<AffirmationCategory>? = null
    @Volatile private var cachedStories: List<StoryGuide>? = null
    @Volatile private var cachedMomTodos: List<PresetTodo>? = null
    @Volatile private var cachedWeekRefs: Map<Int, List<ClinicalRef>>? = null

    /** Preload all bundled English packs off the main thread. Safe to call repeatedly. */
    suspend fun warmUp(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        affirmationCategories(app)
        stories(app)
        momTodos(app)
        weekReferences(app)
    }

    /** Clear in-memory caches (e.g. after downloading updated OTA packs from Cloudflare R2). */
    fun invalidateMemoryCache() {
        cachedAffirmationCategories = null
        cachedStories = null
        cachedMomTodos = null
        cachedWeekRefs = null
    }

    fun affirmationCategories(context: Context): List<AffirmationCategory> {
        cachedAffirmationCategories?.let { return it }
        val loaded = runCatching {
            val text = readPackText(context, "affirmations_en.json") ?: return@runCatching null
            ResourceParsers.parseAffirmations(text).takeIf { it.isNotEmpty() }
        }.getOrNull() ?: fallbackAffirmationCategories()
        cachedAffirmationCategories = loaded
        return loaded
    }

    fun allAffirmations(context: Context): List<Affirmation> =
        affirmationCategories(context).flatMap { it.items }.ifEmpty { Content.affirmations }

    fun stories(context: Context): List<StoryGuide> {
        cachedStories?.let { return it }
        val loaded = runCatching {
            val text = readPackText(context, "stories_en.json") ?: return@runCatching null
            ResourceParsers.parseStories(text)
        }.getOrNull().orEmpty()
        cachedStories = loaded
        return loaded
    }

    fun momTodos(context: Context): List<PresetTodo> {
        cachedMomTodos?.let { return it }
        val loaded = runCatching {
            val text = readPackText(context, "mom_todos_en.json") ?: return@runCatching null
            ResourceParsers.parseMomTodos(text).takeIf { it.isNotEmpty() }
        }.getOrNull() ?: fallbackMomTodos()
        cachedMomTodos = loaded
        return loaded
    }

    fun weekReferences(context: Context): Map<Int, List<ClinicalRef>> {
        cachedWeekRefs?.let { return it }
        val loaded = runCatching {
            val text = readPackText(context, "week_references_en.json") ?: return@runCatching null
            ResourceParsers.parseWeekReferences(text)
        }.getOrNull().orEmpty()
        cachedWeekRefs = loaded
        return loaded
    }

    private fun readPackText(context: Context, filename: String): String? {
        val overrideFile = RemotePackStore.cachedContentFile(context, filename)
        if (overrideFile.isFile && overrideFile.length() > 0L) {
            runCatching { return overrideFile.readText(Charsets.UTF_8) }
        }
        return runCatching {
            context.assets.open("content/$filename").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    private fun fallbackAffirmationCategories(): List<AffirmationCategory> =
        Content.affirmations.groupBy { it.category }.entries.map { (cat, items) ->
            AffirmationCategory(
                id = cat.lowercase().replace(' ', '_'),
                category = cat,
                items = items,
            )
        }

    private fun fallbackMomTodos(): List<PresetTodo> = listOf(
        PresetTodo("fb_1", "First trimester", "Book first antenatal visit"),
        PresetTodo("fb_2", "First trimester", "Start a daily vitamin routine"),
        PresetTodo("fb_3", "Second trimester", "Plan the anatomy scan"),
        PresetTodo("fb_4", "Second trimester", "Choose a hospital or birth centre"),
        PresetTodo("fb_5", "Hospital bag", "Pack the hospital bag"),
        PresetTodo("fb_6", "Third trimester", "Install the car seat"),
        PresetTodo("fb_7", "Bringing baby home", "Stock easy freezer meals"),
    )
}

/**
 * Auto-download static CDN downloader for Cloudflare R2 asset packs (studio ambient soundscapes
 * and over-the-air English content refreshes).
 *
 * Privacy contract:
 * - Only performs anonymous GET requests to [cdnBaseUrl] when auto-download is on (default) or the user taps
 *   to download a soundscape or refresh packs.
 * - Sends no user IDs, cookies, cycle records, or telemetry.
 * - Verifies SHA-256 before committing any downloaded file.
 */
object RemotePackStore {
    private const val DIR_NAME = "cdn_packs"
    private const val MAX_MANIFEST_BYTES = 1_048_576
    private const val MAX_DOWNLOAD_BYTES = 33_554_432L // 32 MB

    /** Configured Cloudflare R2 public URL (set via `-PcdnBaseUrl=https://...`). */
    val cdnBaseUrl: String
        get() = BuildConfig.CDN_BASE_URL.trim().trimEnd('/')

    val isCdnConfigured: Boolean
        get() = cdnBaseUrl.startsWith("https://") // https only: no cleartext CDN

    /**
     * Built-in catalog of the 7 English studio soundscapes staged for Cloudflare R2,
     * used before `v1/manifest.json` has been fetched so the user can see what's available.
     */
    val defaultSoundscapes: List<RemoteSoundscape> = listOf(
        RemoteSoundscape(
            id = "rain",
            title = "Gentle Rain",
            subtitle = "Steady rain on a quiet roof",
            category = "Nature",
            loop = true,
            durationSec = 120.0,
            path = "v1/audio/wellbeing_rain.ogg",
            bytes = 1_707_258L,
            sha256 = "b316fa86defa28254d2e9657189c3b39b891e89596eff597c749b23abbc2ab23",
        ),
        RemoteSoundscape(
            id = "waterfall",
            title = "Waterfall",
            subtitle = "Soft rushing water to drown out noise",
            category = "Nature",
            loop = true,
            durationSec = 43.1,
            path = "v1/audio/wellbeing_waterfall.ogg",
            bytes = 569_028L,
            sha256 = "c38d8cfb0500ca99f8e9484deaeb6bd66d298fadc0e11164a1c80eca289444b6",
        ),
        RemoteSoundscape(
            id = "fire",
            title = "Warm Hearth",
            subtitle = "Crackling embers for slow evenings",
            category = "Cozy",
            loop = true,
            durationSec = 15.1,
            path = "v1/audio/wellbeing_fire.ogg",
            bytes = 256_096L,
            sha256 = "c374c8b0cc67d9a0227f88b7825b2ff9af8079b975899fe26825ca4eba657ff2",
        ),
        RemoteSoundscape(
            id = "wind",
            title = "Night Wind",
            subtitle = "Low evening breeze through leaves",
            category = "Nature",
            loop = true,
            durationSec = 96.8,
            path = "v1/audio/wellbeing_wind.ogg",
            bytes = 1_231_657L,
            sha256 = "4a444a7872203894a78ef94decd2f4687414149a7f5ae1f8e83d562bda630cd5",
        ),
        RemoteSoundscape(
            id = "birds",
            title = "Morning Garden",
            subtitle = "Gentle birdsong at dawn",
            category = "Nature",
            loop = true,
            durationSec = 60.4,
            path = "v1/audio/wellbeing_nature_birds.ogg",
            bytes = 844_087L,
            sha256 = "eaea0af3d8b22d940ab6353b53552cf948a78abcc603faee532ac6235dfca60c",
        ),
        RemoteSoundscape(
            id = "calm_horizon",
            title = "Calm Horizon",
            subtitle = "Slow ambient melody for winding down",
            category = "Music",
            loop = true,
            durationSec = 91.8,
            path = "v1/audio/onboarding_music.ogg",
            bytes = 1_216_576L,
            sha256 = "5bc71164803d0fd250ffdd221abd5be5c6ae412c77bd541a4260a4e6f308ede2",
        ),
        RemoteSoundscape(
            id = "evening_drift",
            title = "Evening Drift",
            subtitle = "Soft instrumental rest loop",
            category = "Music",
            loop = true,
            durationSec = 20.7,
            path = "v1/audio/demo_music.ogg",
            bytes = 288_253L,
            sha256 = "6c7a17211b43a16ab0b9ddd86d28aae71bb75e8720d8a0d8c4b11a4739733375",
        ),
    )

    private fun rootDir(context: Context): File = File(context.applicationContext.filesDir, DIR_NAME)

    // Manifest-supplied ids/filenames become file paths: allow only a safe
    // basename charset so a compromised manifest cannot traverse out of
    // cdn_packs/ (no separators, no "..", no leading dot).
    private fun safeBasename(raw: String): String {
        val name = raw.substringAfterLast('/').substringAfterLast('\\')
        require(name.isNotBlank() && !name.startsWith(".") &&
            name.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' } &&
            !name.contains("..")) { "Unsafe pack name: $raw" }
        return name
    }

    fun cachedAudioFile(context: Context, soundscapeId: String): File =
        File(File(rootDir(context), "audio"), "${safeBasename(soundscapeId)}.ogg")

    fun cachedContentFile(context: Context, filename: String): File =
        File(File(rootDir(context), "content"), safeBasename(filename))

    fun cachedBackgroundFile(context: Context, id: String): File =
        File(File(rootDir(context), "backgrounds"), "${safeBasename(id)}.webp")

    fun cachedAvatarFile(context: Context, id: String): File =
        File(File(rootDir(context), "avatars"), "${safeBasename(id)}.mp4")

    fun isMediaDownloaded(file: File): Boolean = file.isFile && file.length() > 1024L

    /** Built-in catalogs (hashes from the live manifest) so the UI mapping
     *  is stable before the first manifest fetch. */
    val defaultBackgrounds: List<RemoteMediaAsset> = listOf(
        RemoteMediaAsset("bg_period1", "v1/backgrounds/bg_period1.webp", 26704, "18696a160eaed88cdf9f56f0c05b27003805ecc67fcbf413227e5631b4017bba"),
        RemoteMediaAsset("bg_period2", "v1/backgrounds/bg_period2.webp", 24064, "137444b336b2887f348618ef7940d5b9946c3798536a09be44280b6038d3241d"),
        RemoteMediaAsset("bg_period3", "v1/backgrounds/bg_period3.webp", 22790, "aa7e351aa4858b179a42701b1fae19587bb69857bf94026feb149dae257e3fb4"),
        RemoteMediaAsset("bg_get_pregnant1", "v1/backgrounds/bg_get_pregnant1.webp", 19178, "210b6d9cfb16d346d57643bb41425a05886ff1bed950c1c6613b0173c9cd5ac2"),
        RemoteMediaAsset("bg_get_pregnant2", "v1/backgrounds/bg_get_pregnant2.webp", 25456, "038b1f7c1ed9a43f4e4e0380e93234fe52a7c1b736ae1011cb14c52c16ceed73"),
        RemoteMediaAsset("bg_get_pregnant3", "v1/backgrounds/bg_get_pregnant3.webp", 22852, "6885b145dc320872b4bf005f4fed7d632d2a7f2f2829ea23e3a42b23abcf2520"),
    )
    val defaultAvatars: List<RemoteMediaAsset> = listOf(
        RemoteMediaAsset("sienna", "v1/avatars/vid_sienna.mp4", 121571, "541d29a7ab10bf9a9e80330b65597e1911c40c838959de36045de7283ced2d36"),
        RemoteMediaAsset("lauren", "v1/avatars/vid_lauren.mp4", 109900, "c95b87fa3138e7173a6803c271bac540460c0e10a8fd96d1c92922d1b616a261"),
        RemoteMediaAsset("lumia", "v1/avatars/vid_lumia.mp4", 98240, "c86063fab35d94382a2fd4260cbb13114642f584312b568980513de7b4e52854"),
        RemoteMediaAsset("hazel", "v1/avatars/vid_hazel.mp4", 97064, "cf566fc808b7e1dad2763cda3474bd4ca86ec4f30732b140eb4e8952b8fd2148"),
        RemoteMediaAsset("livia", "v1/avatars/vid_livia.mp4", 92227, "d8032874fec5171911888ec8ba23f9891f4b4a7a5611bfba79e374fee65221b4"),
    )

    fun cachedArtFile(context: Context, id: String): File =
        File(File(rootDir(context), "art"), "${safeBasename(id)}.webp")

    /** Original Selvane artwork (generated, Moonphase Plum). Bundled in the
     *  APK assets for now; manifest entries let updates flow via R2. Adding
     *  future art (Discover covers, wellbeing) is data-only: new manifest
     *  entries + a mapping id. */
    val defaultArt: List<RemoteMediaAsset> = listOf(
        RemoteMediaAsset("hero_menstrual", "v1/art/hero_menstrual.webp", 148884, "40b57d3c95f498e60fab025ee860f7023a4423b66c2a761cd1fa44ad8cd0d03f"),
        RemoteMediaAsset("hero_follicular", "v1/art/hero_follicular.webp", 112828, "f85d9b5197062157a8a0230fce7d04f766f6eea3d1307d2013983ac23b1bbd54"),
        RemoteMediaAsset("hero_ovulation", "v1/art/hero_ovulation.webp", 136968, "589fe11d743f4cbe40443e6bc37ff7a261ee71fd4853d9c7a19006a17ea3cba2"),
        RemoteMediaAsset("hero_luteal", "v1/art/hero_luteal.webp", 126042, "f8dd3754825668e0658267b7b97dde5021692a234731f6bf9bc4e979ae08c600"),
        RemoteMediaAsset("hero_trimester1", "v1/art/hero_trimester1.webp", 97682, "39836c2d892f11a3a625f2189f1a3f5b56921f128d45936df0c31ff5b1e13a9c"),
        RemoteMediaAsset("hero_trimester2", "v1/art/hero_trimester2.webp", 137896, "87aa1fd01c38392458a356d559bd55da3e4b33f99c4187c420d97c8411e83715"),
        RemoteMediaAsset("hero_trimester3", "v1/art/hero_trimester3.webp", 137100, "45268cce8318d2328aa459299f388117dd2f7ddaf6c39550a9ea287a069e62f0"),
        RemoteMediaAsset("onboarding_welcome", "v1/art/onboarding_welcome.webp", 116984, "1da7f7162fd65a055707fea2969998f31327f587d8fef4e16f47f0fc14a60e56"),
    )

    suspend fun downloadMediaAsset(
        context: Context,
        asset: RemoteMediaAsset,
        dest: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isCdnConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloudflare CDN URL is not configured yet."))
        }
        runCatching {
            downloadVerified(
                url = "$cdnBaseUrl/${asset.path.trimStart('/')}",
                dest = dest,
                expectedSha256 = asset.sha256,
            )
            dest
        }
    }

    private fun manifestFile(context: Context): File = File(rootDir(context), "manifest.json")

    fun isSoundscapeDownloaded(context: Context, id: String): Boolean {
        val f = cachedAudioFile(context, id)
        return f.isFile && f.length() > 1024L
    }

    fun downloadedSoundscapeIds(context: Context): Set<String> {
        val dir = File(rootDir(context), "audio")
        if (!dir.isDirectory) return emptySet()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".ogg") && it.length() > 1024L }
            ?.map { it.name.removeSuffix(".ogg") }
            ?.toSet()
            .orEmpty()
    }

    fun cachedBytes(context: Context): Long {
        val dir = rootDir(context)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearAllDownloads(context: Context) {
        runCatching { rootDir(context).deleteRecursively() }
        ResourcePacks.invalidateMemoryCache()
    }

    fun deleteSoundscape(context: Context, id: String) {
        runCatching { cachedAudioFile(context, id).delete() }
    }

    fun cachedSoundscapes(context: Context): List<RemoteSoundscape> {
        val file = manifestFile(context)
        if (file.isFile) {
            runCatching {
                val parsed = ResourceParsers.parseManifest(file.readText(Charsets.UTF_8))
                if (parsed.soundscapes.isNotEmpty()) return parsed.soundscapes
            }
        }
        return defaultSoundscapes
    }

    suspend fun fetchManifest(context: Context): Result<RemoteManifest> = withContext(Dispatchers.IO) {
        if (!isCdnConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloudflare CDN URL is not configured yet."))
        }
        runCatching {
            val text = httpGetText("$cdnBaseUrl/v1/manifest.json")
            val parsed = ResourceParsers.parseManifest(text)
            val target = manifestFile(context)
            target.parentFile?.mkdirs()
            target.writeText(text, Charsets.UTF_8)
            parsed
        }
    }

    suspend fun downloadSoundscape(
        context: Context,
        soundscape: RemoteSoundscape,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isCdnConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloudflare CDN URL is not configured yet."))
        }
        runCatching {
            // Prefer fresh manifest entry (with latest sha256/path) if available.
            val fresh = cachedSoundscapes(context).firstOrNull { it.id == soundscape.id } ?: soundscape
            val target = cachedAudioFile(context, fresh.id)
            downloadVerified(
                url = "$cdnBaseUrl/${fresh.path.trimStart('/')}",
                dest = target,
                expectedSha256 = fresh.sha256,
            )
            target
        }
    }

    suspend fun syncBundledContentPacks(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        val manifest = fetchManifest(context).getOrElse { return@withContext Result.failure(it) }
        runCatching {
            var updated = 0
            for (pack in manifest.contentPacks.filter { it.bundledInApk }) {
                val fname = pack.path.substringAfterLast('/')
                val dest = cachedContentFile(context, fname)
                if (dest.isFile && pack.sha256.isNotBlank() && sha256Hex(dest).equals(pack.sha256, ignoreCase = true)) {
                    continue
                }
                downloadVerified(
                    url = "$cdnBaseUrl/${pack.path.trimStart('/')}",
                    dest = dest,
                    expectedSha256 = pack.sha256,
                )
                updated++
            }
            if (updated > 0) ResourcePacks.invalidateMemoryCache()
            updated
        }
    }

    private fun httpGetText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = true
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("CDN returned HTTP $code")
            val bytes = conn.inputStream.use { input ->
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16_384)
                while (true) {
                    val n = input.read(chunk)
                    if (n <= 0) break
                    buf.write(chunk, 0, n)
                    if (buf.size() > MAX_MANIFEST_BYTES) error("CDN manifest too large")
                }
                buf.toByteArray()
            }
            return String(bytes, Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadVerified(url: String, dest: File, expectedSha256: String) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 30_000
            useCaches = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("Download failed (HTTP $code)")
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16_384)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_DOWNLOAD_BYTES) error("Download too large for ${dest.name}")
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                    }
                }
            }
            if (expectedSha256.isNotBlank()) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    tmp.delete()
                    error("Checksum mismatch for ${dest.name}")
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16_384)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Pure-Kotlin parsers for Selvane's English resource JSON packs and Cloudflare R2 manifest.
 * Zero Android framework dependency so they are directly unit-tested on the JVM.
 */
object ResourceParsers {
    fun parseAffirmations(json: String): List<AffirmationCategory> {
        val root = MiniJson.parse(json) as? List<*> ?: return emptyList()
        return root.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = obj.str("id")
            val category = obj.str("category")
            val rawItems = obj["items"] as? List<*> ?: return@mapNotNull null
            val items = rawItems.mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                val itemId = m.str("id")
                val text = m.str("text")
                if (itemId.isBlank() || text.isBlank()) null else Affirmation(itemId, category, text)
            }
            if (id.isBlank() || category.isBlank() || items.isEmpty()) null
            else AffirmationCategory(id, category, items)
        }
    }

    fun parseStories(json: String): List<StoryGuide> {
        val root = MiniJson.parse(json) as? List<*> ?: return emptyList()
        return root.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = obj.str("id")
            val title = obj.str("title")
            val category = obj.str("category").ifBlank { "Wellbeing" }
            val modes = (obj["modes"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.toSet()
                ?.ifEmpty { setOf("period", "ttc", "pregnancy") }
                ?: setOf("period", "ttc", "pregnancy")
            val minutes = (obj["minutes"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 2
            val popular = obj["popular"] as? Boolean ?: false
            val slides = (obj["slides"] as? List<*>)?.mapNotNull { s ->
                val m = s as? Map<*, *> ?: return@mapNotNull null
                val st = m.str("title")
                val tx = m.str("text")
                if (st.isBlank() && tx.isBlank()) null else StorySlide(st.ifBlank { title }, tx)
            }.orEmpty()
            val refs = (obj["references"] as? List<*>)?.mapNotNull { r ->
                val m = r as? Map<*, *> ?: return@mapNotNull null
                val rt = m.str("title")
                if (rt.isBlank()) null else ClinicalRef(rt, m.str("url"))
            }.orEmpty()
            if (id.isBlank() || title.isBlank() || slides.isEmpty()) null
            else StoryGuide(id, title, category, modes, minutes, popular, slides, refs)
        }
    }

    fun parseMomTodos(json: String): List<PresetTodo> {
        val root = MiniJson.parse(json) as? List<*> ?: return emptyList()
        return root.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = obj.str("id")
            val category = obj.str("category").ifBlank { "Mine" }
            val title = obj.str("title")
            if (title.isBlank()) null else PresetTodo(id.ifBlank { title }, category, title)
        }
    }

    fun parseWeekReferences(json: String): Map<Int, List<ClinicalRef>> {
        val root = MiniJson.parse(json) as? Map<*, *> ?: return emptyMap()
        val out = linkedMapOf<Int, List<ClinicalRef>>()
        for ((k, v) in root) {
            val week = k?.toString()?.toIntOrNull() ?: continue
            val list = (v as? List<*>)?.mapNotNull { r ->
                val m = r as? Map<*, *> ?: return@mapNotNull null
                val rt = m.str("title")
                if (rt.isBlank()) null else ClinicalRef(rt, m.str("url"))
            }.orEmpty()
            if (list.isNotEmpty()) out[week] = list
        }
        return out
    }

    fun parseManifest(json: String): RemoteManifest {
        val root = MiniJson.parse(json) as? Map<*, *>
            ?: error("Manifest root must be a JSON object")
        val schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1
        val locale = root.str("locale").ifBlank { "en" }
        val soundscapes = (root["soundscapes"] as? List<*>)?.mapNotNull { s ->
            val m = s as? Map<*, *> ?: return@mapNotNull null
            val id = m.str("id")
            val path = m.str("path")
            if (id.isBlank() || path.isBlank()) null
            else RemoteSoundscape(
                id = id,
                title = m.str("title").ifBlank { id },
                subtitle = m.str("subtitle"),
                category = m.str("category").ifBlank { "Nature" },
                loop = m["loop"] as? Boolean ?: true,
                durationSec = (m["durationSec"] as? Number)?.toDouble() ?: 0.0,
                path = path,
                bytes = (m["bytes"] as? Number)?.toLong() ?: 0L,
                sha256 = m.str("sha256"),
            )
        }.orEmpty()
        val contentPacks = (root["contentPacks"] as? List<*>)?.mapNotNull { p ->
            val m = p as? Map<*, *> ?: return@mapNotNull null
            val id = m.str("id")
            val path = m.str("path")
            if (id.isBlank() || path.isBlank()) null
            else RemoteContentPack(
                id = id,
                path = path,
                bytes = (m["bytes"] as? Number)?.toLong() ?: 0L,
                sha256 = m.str("sha256"),
                description = m.str("description"),
                bundledInApk = m["bundledInApk"] as? Boolean ?: false,
            )
        }.orEmpty()
        fun media(key: String): List<RemoteMediaAsset> =
            (root[key] as? List<*>)?.mapNotNull { a ->
                val m = a as? Map<*, *> ?: return@mapNotNull null
                val id = m.str("id"); val path = m.str("path")
                if (id.isBlank() || path.isBlank()) null
                else RemoteMediaAsset(id, path,
                    (m["bytes"] as? Number)?.toLong() ?: 0L, m.str("sha256"))
            }.orEmpty()
        return RemoteManifest(schemaVersion, locale, soundscapes, contentPacks,
            backgrounds = media("backgrounds"), avatars = media("avatars"), art = media("art"))
    }

    private fun Map<*, *>.str(key: String): String = (this[key] as? String)?.trim().orEmpty()
}

/**
 * Tiny, dependency-free RFC-8259 JSON parser (handles objects, arrays, strings with escapes
 * including surrogate/unicode `\uXXXX`, numbers, booleans, null). Keeps APK + unit tests lean.
 */
internal object MiniJson {
    fun parse(input: String): Any? = Parser(input).parseRoot()

    private class Parser(private val s: String) {
        private var i = 0
        private val n = s.length

        fun parseRoot(): Any? {
            skipWs()
            val v = parseValue()
            skipWs()
            return v
        }

        private fun skipWs() {
            while (i < n) {
                when (s[i]) {
                    ' ', '\t', '\r', '\n' -> i++
                    else -> return
                }
            }
        }

        private fun parseValue(): Any? {
            skipWs()
            if (i >= n) error("Unexpected end of JSON")
            return when (s[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '${s[i]}' at $i")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            i++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (i < n && s[i] == '}') { i++; return map }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                if (i >= n || s[i] != ':') error("Expected ':' at $i")
                i++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (i >= n) error("Unterminated object")
                when (s[i]) {
                    ',' -> i++
                    '}' -> { i++; return map }
                    else -> error("Expected ',' or '}' at $i")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            i++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (i < n && s[i] == ']') { i++; return list }
            while (true) {
                list.add(parseValue())
                skipWs()
                if (i >= n) error("Unterminated array")
                when (s[i]) {
                    ',' -> i++
                    ']' -> { i++; return list }
                    else -> error("Expected ',' or ']' at $i")
                }
            }
        }

        private fun parseString(): String {
            if (s[i] != '"') error("Expected '\"' at $i")
            i++
            val sb = StringBuilder()
            while (i < n) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= n) error("Unterminated escape")
                        when (val esc = s[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > n) error("Truncated unicode escape")
                                val code = s.substring(i, i + 4).toInt(16)
                                i += 4
                                sb.append(code.toChar())
                            }
                            else -> error("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = i
            if (s[i] == '-') i++
            while (i < n && s[i] in '0'..'9') i++
            var isFloat = false
            if (i < n && s[i] == '.') {
                isFloat = true
                i++
                while (i < n && s[i] in '0'..'9') i++
            }
            if (i < n && (s[i] == 'e' || s[i] == 'E')) {
                isFloat = true
                i++
                if (i < n && (s[i] == '+' || s[i] == '-')) i++
                while (i < n && s[i] in '0'..'9') i++
            }
            val token = s.substring(start, i)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun expect(lit: String) {
            if (!s.startsWith(lit, i)) error("Expected '$lit' at $i")
            i += lit.length
        }
    }
}
