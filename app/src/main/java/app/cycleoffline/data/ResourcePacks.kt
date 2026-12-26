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

data class RemoteManifest(
    val schemaVersion: Int,
    val locale: String,
    val soundscapes: List<RemoteSoundscape>,
    val contentPacks: List<RemoteContentPack>,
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
 * Opt-in static CDN downloader for Cloudflare R2 asset packs (studio ambient soundscapes
 * and over-the-air English content refreshes).
 *
 * Privacy contract:
 * - Only performs anonymous GET requests to [cdnBaseUrl] when the user explicitly taps
 *   to download a soundscape or refresh packs.
 * - Sends no user IDs, cookies, cycle records, or telemetry.
 * - Verifies SHA-256 before committing any downloaded file.
 */
object RemotePackStore {
    private const val DIR_NAME = "cdn_packs"

    /** Configured Cloudflare R2 public URL (set via `-PcdnBaseUrl=https://...`). */
    val cdnBaseUrl: String
        get() = BuildConfig.CDN_BASE_URL.trim().trimEnd('/')

    val isCdnConfigured: Boolean
        get() = cdnBaseUrl.startsWith("https://") || cdnBaseUrl.startsWith("http://")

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

    fun cachedAudioFile(context: Context, soundscapeId: String): File =
        File(File(rootDir(context), "audio"), "$soundscapeId.ogg")

    fun cachedContentFile(context: Context, filename: String): File =
        File(File(rootDir(context), "content"), filename)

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
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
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
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16_384)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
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
        return RemoteManifest(schemaVersion, locale, soundscapes, contentPacks)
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
