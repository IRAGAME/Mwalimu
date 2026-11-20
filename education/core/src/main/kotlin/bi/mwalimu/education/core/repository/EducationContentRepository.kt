package bi.mwalimu.education.core.repository

import bi.mwalimu.education.core.model.AssessmentsManifest
import bi.mwalimu.education.core.model.Availability
import bi.mwalimu.education.core.model.EducationModule
import bi.mwalimu.education.core.model.Lesson
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.LibraryEntry
import bi.mwalimu.education.core.model.ModuleId
import bi.mwalimu.education.core.model.ModuleMetadata
import bi.mwalimu.education.core.model.ResourcesManifest
import bi.mwalimu.education.core.model.SourceReferencesManifest
import bi.mwalimu.education.core.model.ValidationReport
import bi.mwalimu.education.core.serialization.EducationJson
import bi.mwalimu.education.core.validation.ValidationIssue
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException

class ContentLoadException(
    val issues: List<ValidationIssue>,
    cause: Throwable? = null,
) : Exception(issues.joinToString("; ") { it.message }, cause)

data class ModuleBundle(
    val entry: LibraryEntry,
    val module: EducationModule,
    val metadata: ModuleMetadata,
    val lessons: Map<LessonId, Lesson>,
    val resources: ResourcesManifest,
    val assessments: AssessmentsManifest,
    val validationReport: ValidationReport,
    val sourceReferences: SourceReferencesManifest? = null,
) {
    val allExercises get() = lessons.values.flatMap { it.exercises }
    val allActivities get() = lessons.values.flatMap { it.activities }
}

/**
 * Loads and parses one content tree. Parsing is strict and never returns a
 * partially loaded module: a missing or malformed document raises an explicit
 * ContentLoadException with a stable issue code and path.
 */
class EducationContentRepository(
    private val source: ContentSource,
) {
    fun loadLibrary(): Library = decode("library.json", Library.serializer())

    fun loadModule(entry: LibraryEntry): EducationModule =
        decode(join(entry.path.value, "module.json"), EducationModule.serializer())

    fun loadBundle(entry: LibraryEntry): ModuleBundle {
        val module = loadModule(entry)
        val metadata = decode(
            join(entry.path.value, module.metadataPath.value),
            ModuleMetadata.serializer(),
        )
        val lessons = linkedMapOf<LessonId, Lesson>()
        for (ref in module.lessons) {
            if (ref.availability == Availability.AVAILABLE) {
                val lessonPath = ref.path ?: throw ContentLoadException(
                    listOf(
                        ValidationIssue(
                            code = "LESSON_PATH_MISSING",
                            message = "La leçon ${ref.lessonId.value} est AVAILABLE mais ne déclare aucun chemin.",
                            path = join(entry.path.value, "module.json"),
                        ),
                    ),
                )
                lessons[ref.lessonId] = decode(
                    join(entry.path.value, lessonPath.value),
                    Lesson.serializer(),
                )
            }
        }
        val resources = decode(
            join(entry.path.value, module.resourcesManifest.value),
            ResourcesManifest.serializer(),
        )
        val assessments = decode(
            join(entry.path.value, module.assessmentsManifest.value),
            AssessmentsManifest.serializer(),
        )
        val report = decode(
            join(entry.path.value, module.validationReportPath.value),
            ValidationReport.serializer(),
        )
        val sourceReferences = module.sourceReferencesManifest?.let { path ->
            decode(join(entry.path.value, path.value), SourceReferencesManifest.serializer())
        }
        return ModuleBundle(
            entry = entry,
            module = module,
            metadata = metadata,
            lessons = lessons,
            resources = resources,
            assessments = assessments,
            validationReport = report,
            sourceReferences = sourceReferences,
        )
    }

    fun loadAll(library: Library): List<ModuleBundle> = library.modules.map(::loadBundle)

    fun findModule(library: Library, moduleId: ModuleId): LibraryEntry? =
        library.modules.firstOrNull { it.moduleId == moduleId }

    fun readText(path: String): String? = source.read(path)?.toString(Charsets.UTF_8)

    fun source(): ContentSource = source

    private fun <T> decode(path: String, deserializer: DeserializationStrategy<T>): T {
        val bytes = source.read(path) ?: throw ContentLoadException(
            listOf(
                ValidationIssue(
                    code = "DOCUMENT_MISSING",
                    message = "Document absent : $path",
                    path = path,
                ),
            ),
        )
        val text = bytes.toString(Charsets.UTF_8)
        return try {
            EducationJson.instance.decodeFromString(deserializer, text)
        } catch (error: SerializationException) {
            throw ContentLoadException(
                listOf(
                    ValidationIssue(
                        code = "DOCUMENT_PARSE",
                        message = "Document invalide ($path) : ${error.message ?: "JSON non conforme"}",
                        path = path,
                    ),
                ),
                error,
            )
        } catch (error: IllegalArgumentException) {
            throw ContentLoadException(
                listOf(
                    ValidationIssue(
                        code = "DOCUMENT_PARSE",
                        message = "Document invalide ($path) : ${error.message ?: "valeur non conforme"}",
                        path = path,
                    ),
                ),
                error,
            )
        }
    }

    companion object {
        fun join(base: String, relative: String): String =
            if (relative.startsWith("/")) relative else "$base/$relative"
    }
}
