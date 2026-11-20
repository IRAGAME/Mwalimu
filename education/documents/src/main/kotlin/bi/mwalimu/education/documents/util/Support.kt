package bi.mwalimu.education.documents.util

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Clock as JavaClock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

interface Timeline {
    fun now(): String
}

class SystemTimeline(private val clock: JavaClock = JavaClock.systemUTC()) : Timeline {
    override fun now(): String = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString()
}

object Ids {
    fun document(): String = "DOC-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(24)
    fun job(): String = "JOB-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(24)
    fun proposal(): String = "PROP-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(24)
    fun reference(): String = "REF-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(24)
    fun validationRecord(): String = "VALR-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(24)
}

object Hashing {
    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object AtomicFiles {
    fun writeBytes(path: Path, bytes: ByteArray) {
        Files.createDirectories(path.parent)
        val temp = Files.createTempFile(path.parent, ".tmp-", ".part")
        try {
            Files.write(temp, bytes)
            move(temp, path)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    fun writeText(path: Path, text: String) = writeBytes(path, text.toByteArray(Charsets.UTF_8))

    fun <T> writeJson(path: Path, serializer: KSerializer<T>, value: T, json: Json) {
        writeText(path, json.encodeToString(serializer, value))
    }

    fun move(source: Path, target: Path) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun deleteTree(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }

    fun copyTree(source: Path, target: Path) {
        require(!Files.exists(target)) { "La destination de sauvegarde existe déjà : $target" }
        Files.walk(source).use { stream ->
            stream.forEach { item ->
                val relative = source.relativize(item)
                val destination = target.resolve(relative)
                if (Files.isDirectory(item)) {
                    Files.createDirectories(destination)
                } else {
                    Files.createDirectories(destination.parent)
                    Files.copy(item, destination)
                }
            }
        }
    }
}

object FileNames {
    private val allowed = Regex("[^A-Za-z0-9._-]")

    fun diskSafe(original: String): String {
        val base = runCatching { Path.of(original).fileName.toString() }.getOrDefault(original)
        val cleaned = allowed.replace(base, "_").trim('.')
        val value = cleaned.ifBlank { "document.bin" }.take(180)
        return value.ifBlank { "document.bin" }
    }
}
