package com.flexiblesoftware.lumoraai.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ProjectSerializer {
    val json: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encode(document: CanvasDocument): String = json.encodeToString(document)

    fun decode(raw: String): CanvasDocument {
        val doc = json.decodeFromString<CanvasDocument>(raw)
        return migrateIfNeeded(doc)
    }

    private fun migrateIfNeeded(doc: CanvasDocument): CanvasDocument {
        // Future schema migrations (v1 -> v2, etc.) live here cleanly
        return if (doc.schemaVersion < CURRENT_PROJECT_SCHEMA_VERSION) {
            doc.copy(schemaVersion = CURRENT_PROJECT_SCHEMA_VERSION)
        } else {
            doc
        }
    }
}
