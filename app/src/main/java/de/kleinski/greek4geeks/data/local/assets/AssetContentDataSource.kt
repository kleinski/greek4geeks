package de.kleinski.greek4geeks.data.local.assets

import android.content.res.AssetManager
import de.kleinski.greek4geeks.data.dto.GlossaryFileDto
import de.kleinski.greek4geeks.data.dto.GrammarModuleDto
import de.kleinski.greek4geeks.data.dto.GrammarTableDto
import de.kleinski.greek4geeks.data.dto.ManifestDto
import de.kleinski.greek4geeks.data.dto.VocabSetDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class AssetContentDataSource(
    private val assetManager: AssetManager,
    private val json: Json = defaultContentJson()
) {
    suspend fun readManifest(): ManifestDto = withContext(Dispatchers.IO) {
        val text = readAssetText("$CONTENT_ROOT/manifest.json")
        json.decodeFromString<ManifestDto>(text)
    }

    suspend fun readModule(relativePath: String): GrammarModuleDto = withContext(Dispatchers.IO) {
        val text = readAssetText("$CONTENT_ROOT/$relativePath")
        json.decodeFromString<GrammarModuleDto>(text)
    }

    suspend fun readTable(relativePath: String): GrammarTableDto = withContext(Dispatchers.IO) {
        val text = readAssetText("$CONTENT_ROOT/$relativePath")
        json.decodeFromString<GrammarTableDto>(text)
    }

    suspend fun readGlossary(): GlossaryFileDto = withContext(Dispatchers.IO) {
        val text = readAssetText("$CONTENT_ROOT/glossary.json")
        json.decodeFromString<GlossaryFileDto>(text)
    }

    suspend fun readVocabSet(relativePath: String): VocabSetDto = withContext(Dispatchers.IO) {
        val text = readAssetText("$CONTENT_ROOT/$relativePath")
        json.decodeFromString<VocabSetDto>(text)
    }

    private fun readAssetText(assetPath: String): String {
        return assetManager.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    companion object {
        private const val CONTENT_ROOT = "content"

        fun defaultContentJson(): Json = Json {
            ignoreUnknownKeys = true
            classDiscriminator = "type"
        }
    }
}
