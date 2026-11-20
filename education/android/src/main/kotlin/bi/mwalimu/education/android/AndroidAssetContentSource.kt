package bi.mwalimu.education.android

import android.content.Context
import android.content.res.AssetManager
import bi.mwalimu.education.core.repository.ContentSource
import bi.mwalimu.education.core.repository.PathSafety

/**
 * Read-only ContentSource over Android assets (normally `assets/education/`).
 *
 * Imported modules stored in filesDir can use a filesystem-backed source in a
 * later phase; this adapter deliberately exposes only the packaged assets.
 */
class AndroidAssetContentSource(
    context: Context,
    private val basePath: String = "education",
) : ContentSource {
    private val assets: AssetManager = context.applicationContext.assets

    override fun exists(path: String): Boolean {
        val assetPath = assetPath(path) ?: return false
        return runCatching {
            assets.open(assetPath).use { true }
        }.getOrDefault(false)
    }

    override fun read(path: String): ByteArray? {
        val assetPath = assetPath(path) ?: return null
        return runCatching {
            assets.open(assetPath).use { it.readBytes() }
        }.getOrNull()
    }

    override fun size(path: String): Long? = read(path)?.size?.toLong()

    override fun list(path: String): List<String> {
        val assetPath = assetPath(path) ?: return emptyList()
        return runCatching {
            assets.list(assetPath)
                ?.filter { exists("$path/$it") }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun assetPath(path: String): String? {
        if (!PathSafety.isSafeRelative(path)) return null
        if (basePath.isBlank()) return path
        if (!PathSafety.isSafeRelative(basePath)) return null
        return "$basePath/$path"
    }
}
