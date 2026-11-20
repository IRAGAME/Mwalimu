package bi.mwalimu.education.core.repository

import bi.mwalimu.education.core.model.IdentifierRules
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Read-only access to a content tree (assets in Android, files in the CLI).
 *
 * Paths are always relative to the education root, use '/' separators, and are
 * resolved inside the root. No caller-provided absolute path is accepted.
 */
interface ContentSource {
    fun exists(path: String): Boolean
    fun read(path: String): ByteArray?
    fun size(path: String): Long?
    fun list(path: String): List<String>
}

object PathSafety {
    fun isSafeRelative(path: String): Boolean {
        if (path.isBlank() || path.length > 255) return false
        if (path.startsWith('/') || path.contains('\\')) return false
        if (!IdentifierRules.RELATIVE_PATH.matches(path)) return false
        return path.split('/').none { it.isEmpty() || it == "." || it == ".." }
    }
}

class FilesystemContentSource(root: Path) : ContentSource {
    private val root: Path = root.toAbsolutePath().normalize()

    private fun resolve(path: String): Path? {
        if (!PathSafety.isSafeRelative(path)) return null
        val candidate = root.resolve(path).normalize()
        if (!candidate.startsWith(root)) return null
        return candidate
    }

    override fun exists(path: String): Boolean {
        val target = resolve(path) ?: return false
        if (!Files.isRegularFile(target)) return false
        return isInsideRoot(target)
    }

    override fun read(path: String): ByteArray? {
        val target = resolve(path) ?: return null
        if (!Files.isRegularFile(target) || !isInsideRoot(target)) return null
        return runCatching { Files.readAllBytes(target) }.getOrNull()
    }

    override fun size(path: String): Long? {
        val target = resolve(path) ?: return null
        if (!Files.isRegularFile(target) || !isInsideRoot(target)) return null
        return runCatching { Files.size(target) }.getOrNull()
    }

    override fun list(path: String): List<String> {
        val target = resolve(path) ?: return emptyList()
        if (!Files.isDirectory(target) || !isInsideRoot(target)) return emptyList()
        return runCatching {
            Files.list(target).use { stream ->
                stream.filter { Files.isRegularFile(it) }
                    .map { it.fileName.toString() }
                    .sorted()
                    .toList()
            }
        }.getOrDefault(emptyList())
    }

    private fun isInsideRoot(target: Path): Boolean = runCatching {
        val realRoot = root.toRealPath()
        val realTarget = target.toRealPath()
        realTarget.startsWith(realRoot)
    }.getOrDefault(false)

    companion object {
        fun of(path: String): FilesystemContentSource = FilesystemContentSource(Paths.get(path))
    }
}
