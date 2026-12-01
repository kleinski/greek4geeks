package de.kleinski.greek4geeks.data.remote

import android.content.Context
import de.kleinski.greek4geeks.data.dto.GlossaryFileDto
import de.kleinski.greek4geeks.data.dto.GrammarModuleDto
import de.kleinski.greek4geeks.data.dto.GrammarTableDto
import de.kleinski.greek4geeks.data.dto.ManifestDto
import de.kleinski.greek4geeks.data.dto.VocabSetDto
import de.kleinski.greek4geeks.data.local.assets.AssetContentDataSource
import de.kleinski.greek4geeks.domain.model.ContentSyncResult
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object SemVerComparator {
    fun compare(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isCompatibleSchema(schemaVersion: String): Boolean =
        schemaVersion.startsWith("0.1.")
}

class ContentSyncManager(
    context: Context,
    private val assetDataSource: AssetContentDataSource,
    private val baseRawUrl: String = DEFAULT_REMOTE_BASE_URL,
    private val json: Json = AssetContentDataSource.defaultContentJson()
) {
    private val cache = ContentCache(context.filesDir)
    private val updateMutex = Mutex()

    suspend fun isUsingCachedContent(): Boolean = withContext(Dispatchers.IO) {
        val cachedManifest = readCachedManifestOrNull() ?: return@withContext false
        if (!SemVerComparator.isCompatibleSchema(cachedManifest.schemaVersion)) return@withContext false
        val bundledManifest = assetDataSource.readManifest()
        SemVerComparator.compare(cachedManifest.contentVersion, bundledManifest.contentVersion) > 0
    }

    suspend fun readActiveManifest(): ManifestDto = withContext(Dispatchers.IO) {
        if (isUsingCachedContent()) {
            readCachedManifestOrNull() ?: assetDataSource.readManifest()
        } else {
            assetDataSource.readManifest()
        }
    }

    suspend fun readActiveModule(relativePath: String): GrammarModuleDto = withContext(Dispatchers.IO) {
        if (isUsingCachedContent()) {
            val file = File(cache.activeDirectory(), relativePath)
            if (file.isFile) {
                return@withContext json.decodeFromString<GrammarModuleDto>(file.readText(Charsets.UTF_8))
            }
        }
        assetDataSource.readModule(relativePath)
    }

    suspend fun readActiveTable(relativePath: String): GrammarTableDto = withContext(Dispatchers.IO) {
        if (isUsingCachedContent()) {
            val file = File(cache.activeDirectory(), relativePath)
            if (file.isFile) {
                return@withContext json.decodeFromString<GrammarTableDto>(file.readText(Charsets.UTF_8))
            }
        }
        assetDataSource.readTable(relativePath)
    }

    suspend fun readActiveGlossary(): GlossaryFileDto = withContext(Dispatchers.IO) {
        if (isUsingCachedContent()) {
            val file = File(cache.activeDirectory(), "glossary.json")
            if (file.isFile) {
                return@withContext json.decodeFromString<GlossaryFileDto>(file.readText(Charsets.UTF_8))
            }
        }
        assetDataSource.readGlossary()
    }

    suspend fun readActiveVocabSet(relativePath: String): VocabSetDto = withContext(Dispatchers.IO) {
        if (isUsingCachedContent()) {
            val file = File(cache.activeDirectory(), relativePath)
            if (file.isFile) {
                return@withContext json.decodeFromString<VocabSetDto>(file.readText(Charsets.UTF_8))
            }
        }
        assetDataSource.readVocabSet(relativePath)
    }

    internal suspend fun checkForUpdate(currentVersion: String, usingCache: Boolean): ContentUpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val remoteText = fetchText("${baseRawUrl}manifest.json")
                val remote = json.decodeFromString<ManifestDto>(remoteText)
                val compatible = SemVerComparator.isCompatibleSchema(remote.schemaVersion)
                val newer = compatible && SemVerComparator.compare(remote.contentVersion, currentVersion) > 0
                ContentUpdateInfo(
                    currentVersion = currentVersion,
                    remoteVersion = remote.contentVersion,
                    isUpdateAvailable = newer,
                    isFromCache = usingCache
                )
            }.getOrNull()
        }

    internal suspend fun syncFromRemote(
        force: Boolean,
        publishUpdate: suspend (activate: () -> Unit) -> Unit
    ): ContentSyncResult = updateMutex.withLock {
        downloadUpdate(force, publishUpdate)
    }

    private suspend fun downloadUpdate(
        force: Boolean,
        publishUpdate: suspend (activate: () -> Unit) -> Unit
    ): ContentSyncResult = withContext(Dispatchers.IO) {
        try {
            val current = readActiveManifest()
            val remoteManifestText = fetchText("${baseRawUrl}manifest.json")
            val remoteManifest = json.decodeFromString<ManifestDto>(remoteManifestText)

            if (!SemVerComparator.isCompatibleSchema(remoteManifest.schemaVersion)) {
                return@withContext ContentSyncResult.IncompatibleSchema(remoteManifest.schemaVersion)
            }

            if (!force && SemVerComparator.compare(remoteManifest.contentVersion, current.contentVersion) <= 0) {
                return@withContext ContentSyncResult.UpToDate(current.contentVersion)
            }

            val stagingDir = cache.prepareUpdate()

            writeStaged(stagingDir, "manifest.json", remoteManifestText)

            for (table in remoteManifest.tables) {
                ensureActive()
                val raw = fetchText("$baseRawUrl${table.path}")
                json.decodeFromString<GrammarTableDto>(raw) // validate before swap
                writeStaged(stagingDir, table.path, raw)
            }

            for (module in remoteManifest.modules) {
                ensureActive()
                val raw = fetchText("$baseRawUrl${module.path}")
                json.decodeFromString<GrammarModuleDto>(raw) // validate before swap
                writeStaged(stagingDir, module.path, raw)
            }

            for (vocabSet in remoteManifest.vocabSets) {
                ensureActive()
                val raw = fetchText("$baseRawUrl${vocabSet.path}")
                json.decodeFromString<VocabSetDto>(raw) // validate before swap
                writeStaged(stagingDir, vocabSet.path, raw)
            }

            ensureActive()
            // Glossary is optional for backwards compatibility
            val glossaryRaw = runCatching {
                fetchText("${baseRawUrl}glossary.json").also { json.decodeFromString<GlossaryFileDto>(it) }
            }.getOrNull()
            if (glossaryRaw != null) writeStaged(stagingDir, "glossary.json", glossaryRaw)

            publishUpdate {
                ensureActive()
                cache.activate(stagingDir)
            }

            ContentSyncResult.Updated(
                oldVersion = current.contentVersion,
                newVersion = remoteManifest.contentVersion,
                moduleCount = remoteManifest.modules.size,
                tableCount = remoteManifest.tables.size
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ContentSyncResult.Error(e.message ?: "Verbindung zu GitHub fehlgeschlagen.")
        }
    }

    private fun readCachedManifestOrNull(): ManifestDto? {
        val file = File(cache.activeDirectory(), "manifest.json")
        if (!file.isFile) return null
        return runCatching {
            json.decodeFromString<ManifestDto>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun writeStaged(stagingDir: File, relativePath: String, content: String) {
        val target = File(stagingDir, relativePath).canonicalFile
        require(target.toPath().startsWith(stagingDir.canonicalFile.toPath())) {
            "Ungültiger Content-Pfad: $relativePath"
        }
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)
    }

    private fun fetchText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "greek4geeks-Android")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code beim Laden von $urlString")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val DEFAULT_REMOTE_BASE_URL =
            "https://raw.githubusercontent.com/kleinski/greek4geeks/main/app/src/main/assets/content/"
    }
}
