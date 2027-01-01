package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ExamModule(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val rtdbPath: String,
    val dailyModuleKey: String
) {
    NMCLE(
        id = "nmcle",
        displayName = "NMCLE",
        shortName = "NMCLE",
        subtitle = "Nepal Medical Council Licensing Exam",
        rtdbPath = "mcq_sets",
        dailyModuleKey = "nmcle"
    ),
    PGCEE(
        id = "pgcee",
        displayName = "PGCEE",
        shortName = "PGCEE",
        subtitle = "MECEE-PG & NEET-PG Medical Entrance",
        rtdbPath = "neetpg_mcq_sets",
        dailyModuleKey = "pgcee"
    ),
    NURSING(
        id = "nursing",
        displayName = "Nursing License",
        shortName = "Nursing",
        subtitle = "Nepal Nursing Council Licensing Exam",
        rtdbPath = "nursing_license_mcq_sets",
        dailyModuleKey = "nursing"
    );

    companion object {
        fun fromId(raw: String?): ExamModule {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull {
                it.id == normalized ||
                    it.dailyModuleKey == normalized ||
                    (normalized == "neetpg" && it == PGCEE) ||
                    (normalized == "nursing_license" && it == NURSING)
            } ?: NMCLE
        }
    }
}
