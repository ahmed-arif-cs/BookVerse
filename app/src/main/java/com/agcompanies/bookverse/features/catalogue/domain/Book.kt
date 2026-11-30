package com.agcompanies.bookverse.features.catalogue.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

enum class BookLanguage(val code: String) {
    @SerialName("en")
    EN("en"),
    @SerialName("ur")
    UR("ur");

    companion object {
        fun fromCode(value: String): BookLanguage = entries.firstOrNull {
            it.code.equals(value, ignoreCase = true)
        } ?: throw IllegalArgumentException("Invalid value for language: $value")
    }
}

enum class BookFormat(val extension: String) {
    @SerialName("epub")
    EPUB("epub"),
    @SerialName("pdf")
    PDF("pdf"),
    @SerialName("cbz")
    CBZ("cbz");

    companion object {
        fun fromCode(value: String): BookFormat = entries.firstOrNull {
            it.extension.equals(value, ignoreCase = true)
        } ?: throw IllegalArgumentException("Invalid value for format: $value")
    }
}

@Serializable
data class Book(
    val id: String,
    val title: String,
    val authors: List<String>,
    val language: BookLanguage,
    val category: String,
    val description: String,
    val coverUrl: String? = null,
    val format: BookFormat,
    val fileUrl: String,
    val fileSizeBytes: Long,
    val checksum: String,
    val source: String,
    val license: String,
    val attribution: String,
    val permissionStatus: String,
    val addedAtIso: String,
    val downloadCount: Int? = null,
) {
    val authorLabel: String
        get() = authors.joinToString(", ")

    val isFree: Boolean
        get() {
            val normalized = license.lowercase()
            return normalized.contains("free") ||
                normalized.contains("public domain") ||
                normalized.contains("creative commons")
        }

    val isPublicDomain: Boolean
        get() = license.lowercase().contains("public domain")

    fun toJsonString(): String = jsonCodec.encodeToString(serializer(), this)

    companion object {
        private val jsonCodec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJsonString(raw: String): Book {
            val obj = jsonCodec.parseToJsonElement(raw).jsonObject
            return fromJsonObject(obj)
        }

        fun fromJsonObject(obj: JsonObject): Book {
            val id = requireNonBlankString(obj, "id")
            val title = requireNonBlankString(obj, "title")
            val authors = requireNonEmptyStringList(obj, "authors")
            val languageRaw = requireNonBlankString(obj, "language")
            val language = BookLanguage.fromCode(languageRaw)
            val category = requireNonBlankString(obj, "category")
            val description = requireNonBlankString(obj, "description")
            val coverUrl = optionalString(obj, "coverUrl")
            val formatRaw = requireNonBlankString(obj, "format")
            val format = BookFormat.fromCode(formatRaw)
            val fileUrl = requireNonBlankString(obj, "fileUrl")
            val fileSizeBytes = requireNonNegativeLong(obj, "fileSizeBytes")
            val checksum = requireNonBlankString(obj, "checksum")
            val source = requireNonBlankString(obj, "source")
            val license = requireNonBlankString(obj, "license")
            val attribution = requireNonBlankString(obj, "attribution")
            val permissionStatus = requireNonBlankString(obj, "permissionStatus")
            val addedAtIso = requireNonBlankString(obj, "addedAtIso")
            val downloadCount = optionalNonNegativeInt(obj, "downloadCount")

            return Book(
                id = id,
                title = title,
                authors = authors,
                language = language,
                category = category,
                description = description,
                coverUrl = coverUrl,
                format = format,
                fileUrl = fileUrl,
                fileSizeBytes = fileSizeBytes,
                checksum = checksum,
                source = source,
                license = license,
                attribution = attribution,
                permissionStatus = permissionStatus,
                addedAtIso = addedAtIso,
                downloadCount = downloadCount,
            )
        }

        private fun requireNonBlankString(obj: JsonObject, key: String): String {
            val el = obj[key] as? JsonPrimitive
                ?: throw IllegalArgumentException("Missing or invalid required field: $key")
            if (!el.isString || el.content.isBlank()) {
                throw IllegalArgumentException("Missing or invalid required field: $key")
            }
            return el.content
        }

        private fun optionalString(obj: JsonObject, key: String): String? {
            val el: JsonElement = obj[key] ?: return null
            if (el is JsonNull) return null
            val primitive = el as? JsonPrimitive
                ?: throw IllegalArgumentException("Invalid optional field: $key")
            if (!primitive.isString) {
                throw IllegalArgumentException("Invalid optional field: $key")
            }
            return primitive.content
        }

        private fun requireNonNegativeLong(obj: JsonObject, key: String): Long {
            val el = obj[key] as? JsonPrimitive
                ?: throw IllegalArgumentException("Missing or invalid required field: $key")
            val value = el.content.toLongOrNull()
                ?: throw IllegalArgumentException("Missing or invalid required field: $key")
            if (value < 0L) {
                throw IllegalArgumentException("Missing or invalid required field: $key")
            }
            return value
        }

        private fun optionalNonNegativeInt(obj: JsonObject, key: String): Int? {
            val el = obj[key] ?: return null
            if (el is JsonNull) return null
            val primitive = el as? JsonPrimitive
                ?: throw IllegalArgumentException("Invalid optional field: $key")
            val value = primitive.intOrNull
                ?: throw IllegalArgumentException("Invalid optional field: $key")
            if (value < 0) {
                throw IllegalArgumentException("Invalid optional field: $key")
            }
            return value
        }

        private fun requireNonEmptyStringList(obj: JsonObject, key: String): List<String> {
            val arr = obj[key] as? JsonArray
                ?: throw IllegalArgumentException("Missing or invalid required field: $key")
            if (arr.isEmpty()) {
                throw IllegalArgumentException("Missing or invalid required field: $key")
            }
            return arr.map { element ->
                val primitive = element as? JsonPrimitive
                if (primitive == null || !primitive.isString || primitive.content.isBlank()) {
                    throw IllegalArgumentException("Missing or invalid required field: $key")
                }
                primitive.content
            }
        }
    }
}
