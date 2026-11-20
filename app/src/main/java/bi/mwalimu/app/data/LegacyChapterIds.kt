package bi.mwalimu.app.data

/**
 * Anciens identifiants du contenu de démonstration `math_8e.json`.
 *
 * Ils sont migrés vers les identifiants stables du module Education Core
 * `BI-G8-MAT-001` afin de conserver les résultats de quiz déjà enregistrés.
 */
internal val LEGACY_CHAPTER_ID_MIGRATIONS = mapOf(
    "math8-fractions" to "MAT-G8-001",
    "math8-equations" to "MAT-G8-002",
    "math8-pythagore" to "MAT-G8-003",
    "math8-pourcentages" to "MAT-G8-004",
)
