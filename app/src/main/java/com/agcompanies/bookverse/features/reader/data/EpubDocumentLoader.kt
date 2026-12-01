package com.agcompanies.bookverse.features.reader.data

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.reader.domain.ReaderChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.File
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

class EpubDocumentLoader(
    private val validator: BookFileValidator = BookFileValidator(),
) {
    suspend fun loadEpub(file: File, book: Book): List<ReaderChapter> = withContext(Dispatchers.IO) {
        if (book.format != BookFormat.EPUB) {
            throw FileValidationException("This book is not an EPUB.")
        }
        val bytes = runCatching { file.readBytes() }.getOrElse {
            throw FileValidationException("The downloaded EPUB could not be read: ${it.message}")
        }
        validator.validateBytes(bytes, book)
        parseEpubBytes(bytes)
    }

    suspend fun validatePdf(file: File, book: Book) = withContext(Dispatchers.IO) {
        if (book.format != BookFormat.PDF) {
            throw FileValidationException("This book is not a PDF.")
        }
        validator.validateFile(file, book)
    }

    internal fun parseEpubBytes(bytes: ByteArray): List<ReaderChapter> {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
            }
        }

        val containerXml = entries["META-INF/container.xml"]?.toString(Charsets.UTF_8)
            ?: throw FileValidationException("The EPUB container metadata is missing.")
        val opfPath = parseOpfPath(containerXml)
            ?: throw FileValidationException("The EPUB rootfile path is missing.")
        val opfContent = entries[opfPath]?.toString(Charsets.UTF_8)
            ?: throw FileValidationException("The EPUB package document is missing.")

        val baseDir = opfPath.substringBeforeLast('/', "")
        val (manifest, spineIds, ncxPath) = parseOpf(opfContent)
        val tocTitles = ncxPath?.let { resolvePath(baseDir, it) }
            ?.let { entries[it]?.toString(Charsets.UTF_8) }
            ?.let { parseNcxTitles(it, baseDir) }
            .orEmpty()

        val chapters = mutableListOf<ReaderChapter>()
        spineIds.forEachIndexed { index, idRef ->
            val href = manifest[idRef] ?: return@forEachIndexed
            val fullPath = resolvePath(baseDir, href)
            val html = entries[fullPath]?.toString(Charsets.UTF_8) ?: return@forEachIndexed
            val text = htmlToPlainText(html)
            if (text.isNotBlank()) {
                val headingTitle = extractTitleFromHtml(html)
                val tocTitle = tocTitles[fullPath]
                val title = when {
                    !tocTitle.isNullOrBlank() -> tocTitle
                    !headingTitle.isNullOrBlank() -> headingTitle
                    else -> "Chapter ${index + 1}"
                }
                chapters.add(ReaderChapter(title = title, text = text))
            }
        }

        if (chapters.isEmpty()) {
            throw FileValidationException("The EPUB contains no readable chapters.")
        }
        return chapters
    }

    private fun parseOpfPath(containerXml: String): String? {
        val doc = parseXmlDocument(containerXml)
        val rootfiles = doc.getElementsByTagNameNS("*", "rootfile")
        for (i in 0 until rootfiles.length) {
            val el = rootfiles.item(i) as? Element ?: continue
            val fullPath = el.getAttribute("full-path")
            if (!fullPath.isNullOrBlank()) return fullPath
        }
        return null
    }

    private data class OpfData(
        val manifest: Map<String, String>,
        val spineIds: List<String>,
        val ncxHref: String?,
    )

    private fun parseOpf(opfXml: String): OpfData {
        val doc = parseXmlDocument(opfXml)
        val manifest = LinkedHashMap<String, String>()
        val spine = mutableListOf<String>()
        var ncxId: String? = null
        var ncxHref: String? = null

        val items = doc.getElementsByTagNameNS("*", "item")
        for (i in 0 until items.length) {
            val el = items.item(i) as? Element ?: continue
            val id = el.getAttribute("id")
            val href = el.getAttribute("href")
            val mediaType = el.getAttribute("media-type")
            if (id.isNotBlank() && href.isNotBlank()) {
                manifest[id] = href
                if (mediaType == "application/x-dtbncx+xml") {
                    ncxHref = href
                }
            }
        }

        val spines = doc.getElementsByTagNameNS("*", "spine")
        if (spines.length > 0) {
            val spineEl = spines.item(0) as? Element
            val tocAttr = spineEl?.getAttribute("toc")
            if (!tocAttr.isNullOrBlank()) ncxId = tocAttr
        }

        val itemRefs = doc.getElementsByTagNameNS("*", "itemref")
        for (i in 0 until itemRefs.length) {
            val el = itemRefs.item(i) as? Element ?: continue
            val idRef = el.getAttribute("idref")
            if (idRef.isNotBlank()) spine.add(idRef)
        }

        if (ncxHref == null && ncxId != null) {
            ncxHref = manifest[ncxId]
        }
        return OpfData(manifest = manifest, spineIds = spine, ncxHref = ncxHref)
    }

    private fun parseNcxTitles(ncxXml: String, opfBaseDir: String): Map<String, String> {
        val titles = LinkedHashMap<String, String>()
        val doc = parseXmlDocument(ncxXml)
        val navPoints = doc.getElementsByTagNameNS("*", "navPoint")
        for (i in 0 until navPoints.length) {
            val navPoint = navPoints.item(i) as? Element ?: continue
            val textNodes = navPoint.getElementsByTagNameNS("*", "text")
            val contentNodes = navPoint.getElementsByTagNameNS("*", "content")
            val label = (textNodes.item(0) as? Element)?.textContent?.trim()
            val src = (contentNodes.item(0) as? Element)?.getAttribute("src")?.substringBefore('#')
            if (!label.isNullOrBlank() && !src.isNullOrBlank()) {
                titles[resolvePath(opfBaseDir, src)] = label
            }
        }
        return titles
    }

    private fun resolvePath(baseDir: String, relative: String): String {
        val cleanRelative = relative.substringBefore('#').trimStart('/')
        return if (baseDir.isBlank()) cleanRelative else "$baseDir/$cleanRelative"
    }

    private fun parseXmlDocument(xml: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }
        return factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    }

    companion object {
        private val BLOCKED_TAGS_REGEX = Regex(
            "<(script|style|iframe|object|embed|noscript)\\b[^>]*>[\\s\\S]*?</\\1\\s*>",
            RegexOption.IGNORE_CASE,
        )
        private val BR_REGEX = Regex("<\\s*br\\s*/?\\s*>", RegexOption.IGNORE_CASE)
        private val BLOCK_END_REGEX = Regex(
            "</\\s*(p|div|h[1-6]|li|blockquote|section|article|tr)\\s*>",
            RegexOption.IGNORE_CASE,
        )
        private val ANY_TAG_REGEX = Regex("<[^>]+>")
        private val HEADING_REGEX = Regex("<(h[1-3]|title)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        fun extractTitleFromHtml(source: String): String? {
            val match = HEADING_REGEX.find(source) ?: return null
            val cleaned = unescapeHtml(ANY_TAG_REGEX.replace(match.groupValues[2], "")).trim()
            return cleaned.takeIf { it.isNotBlank() }
        }

        fun htmlToPlainText(source: String): String {
            val stripped = BLOCKED_TAGS_REGEX.replace(source, "")
            val withNewlines = BR_REGEX.replace(stripped, "\n")
            val withParagraphs = BLOCK_END_REGEX.replace(withNewlines, "\n\n")
            val withoutTags = ANY_TAG_REGEX.replace(withParagraphs, "")
            val decoded = unescapeHtml(withoutTags)
            return decoded
                .replace(Regex("[\\t ]+"), " ")
                .replace(Regex("\\n[\\t ]+"), "\n")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()
        }

        private fun unescapeHtml(text: String): String {
            return text
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
        }
    }
}
