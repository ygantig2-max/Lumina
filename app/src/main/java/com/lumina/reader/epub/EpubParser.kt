package com.lumina.reader.epub

import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.epub.model.EpubMetadata
import com.lumina.reader.epub.model.ParsedChapter
import com.lumina.reader.epub.model.ParsedEpubBook
import com.lumina.reader.epub.model.SpineItem
import com.lumina.reader.epub.model.TocItem
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class EpubParser {

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String
    )

    @Throws(IOException::class)
    fun parseBook(
        epubFile: File,
        coverOutputDir: File,
        bookId: String
    ): ParsedEpubBook {
        ZipFile(epubFile).use { zip ->
            val opfPath = readOpfPath(zip)
            val opfDir = parentDir(opfPath)
            val opfXml = readEntryText(zip, opfPath)
                ?: throw IOException("File OPF tidak ditemukan: $opfPath")
            val opfDoc = Jsoup.parse(opfXml, "", Parser.xmlParser())

            val metadata = parseMetadata(opfDoc, fallbackTitle = epubFile.nameWithoutExtension)
            val manifest = parseManifest(opfDoc, opfDir)
            val spine = parseSpine(opfDoc, manifest)
            val coverPath = extractCover(zip, opfDoc, manifest, coverOutputDir, bookId)
            val toc = parseToc(zip, opfDoc, manifest, spine)
            val estimatedWords = estimateTotalWords(zip, spine)

            return ParsedEpubBook(
                metadata = metadata,
                coverPath = coverPath,
                spine = spine,
                toc = toc,
                estimatedTotalWords = estimatedWords
            )
        }
    }

    @Throws(IOException::class)
    fun parseChapter(
        epubFile: File,
        spineItem: SpineItem,
        fallbackTitle: String? = null
    ): ParsedChapter {
        ZipFile(epubFile).use { zip ->
            val xhtml = readEntryText(zip, spineItem.href)
                ?: throw IOException("Bab tidak ditemukan dalam EPUB: ${spineItem.href}")
            val chapterDir = parentDir(spineItem.href)
            val parsedResult = XhtmlBlockParser.parseWithFootnotes(xhtml, chapterDir = chapterDir)
            val blocks = parsedResult.blocks
            val allFootnotes = LinkedHashMap(parsedResult.footnotes)

            // Resolve catatan kaki yang mengarah ke file catatan terpisah dalam EPUB yang sama
            if (parsedResult.externalFootnoteRefs.isNotEmpty()) {
                val refsByFile = parsedResult.externalFootnoteRefs.groupBy { it.substringBefore('#') }
                for ((filePath, keys) in refsByFile) {
                    val extXml = readEntryText(zip, filePath) ?: continue
                    val extDoc = Jsoup.parse(extXml, "", Parser.xmlParser())
                    for (fullKey in keys) {
                        val fragId = fullKey.substringAfter('#')
                        val targetEl = extDoc.getElementById(fragId)
                            ?: extDoc.selectFirst("[id=$fragId]")
                        val noteText = targetEl?.text()?.replace(Regex("\\s+"), " ")?.trim()
                        if (!noteText.isNullOrBlank()) {
                            allFootnotes[fullKey] = noteText.take(2000)
                        }
                    }
                }
            }

            val detectedTitle = blocks
                .firstOrNull { it is ContentBlock.Heading }
                ?.let { (it as ContentBlock.Heading).text.text }
                ?: fallbackTitle
            val words = blocks.sumOf { block ->
                when (block) {
                    is ContentBlock.Heading -> countWords(block.text.text)
                    is ContentBlock.Paragraph -> countWords(block.text.text)
                    is ContentBlock.Quote -> countWords(block.text.text)
                    is ContentBlock.ListItem -> countWords(block.text.text)
                    is ContentBlock.Image, is ContentBlock.Divider -> 0
                }
            }
            return ParsedChapter(
                chapterIndex = spineItem.index,
                title = detectedTitle,
                blocks = blocks,
                wordCount = words,
                footnotes = allFootnotes
            )
        }
    }

    fun readImageBytes(epubFile: File, entryPaths: Set<String>): Map<String, ByteArray> {
        if (entryPaths.isEmpty()) return emptyMap()
        val result = HashMap<String, ByteArray>(entryPaths.size)
        ZipFile(epubFile).use { zip ->
            for (path in entryPaths) {
                val entry = findZipEntry(zip, path) ?: continue
                zip.getInputStream(entry).use { input ->
                    result[path] = input.readBytes()
                }
            }
        }
        return result
    }

    private fun readOpfPath(zip: ZipFile): String {
        val containerXml = readEntryText(zip, "META-INF/container.xml")
            ?: throw IOException("META-INF/container.xml tidak ditemukan")
        val doc = Jsoup.parse(containerXml, "", Parser.xmlParser())
        val rootfile = doc.selectFirst("rootfile[full-path]")
            ?: throw IOException("Tag rootfile tidak ditemukan di container.xml")
        return rootfile.attr("full-path").trim()
    }

    private fun parseMetadata(opfDoc: Document, fallbackTitle: String): EpubMetadata {
        val title = opfDoc.selectFirst("dc|title, title")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackTitle

        val authors = opfDoc.select("dc|creator, creator")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        val author = if (authors.isNotEmpty()) authors.joinToString(", ") else "Penulis Tidak Diketahui"

        val language = opfDoc.selectFirst("dc|language, language")
            ?.text()
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        // EPUB 3 belongs-to-collection + group-position, fallback ke Calibre/EPUB 2 meta
        var seriesName: String? = null
        var seriesIndex: Float? = null

        val collectionEl = opfDoc.selectFirst("metadata > meta[property=belongs-to-collection]")
        if (collectionEl != null) {
            seriesName = collectionEl.text().trim().takeIf { it.isNotBlank() }
            val colId = collectionEl.attr("id").trim()
            if (colId.isNotEmpty()) {
                val posEl = opfDoc.selectFirst("metadata > meta[refines=#$colId][property=group-position]")
                seriesIndex = posEl?.text()?.trim()?.toFloatOrNull()
            }
        }
        if (seriesName == null) {
            val calibreSeries = opfDoc.selectFirst("metadata > meta[name=calibre:series]")
            seriesName = calibreSeries?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
            val calibreIdx = opfDoc.selectFirst("metadata > meta[name=calibre:series_index]")
            seriesIndex = calibreIdx?.attr("content")?.trim()?.toFloatOrNull()
        }

        return EpubMetadata(
            title = title,
            author = author,
            language = language,
            seriesName = seriesName,
            seriesIndex = seriesIndex
        )
    }

    private fun parseManifest(opfDoc: Document, opfDir: String): Map<String, ManifestItem> {
        val map = LinkedHashMap<String, ManifestItem>()
        opfDoc.select("manifest > item").forEach { item ->
            val id = item.attr("id").trim()
            val rawHref = item.attr("href").trim()
            if (id.isNotEmpty() && rawHref.isNotEmpty()) {
                val resolvedHref = resolvePath(opfDir, rawHref)
                map[id] = ManifestItem(
                    id = id,
                    href = resolvedHref,
                    mediaType = item.attr("media-type").trim(),
                    properties = item.attr("properties").trim()
                )
            }
        }
        return map
    }

    private fun parseSpine(opfDoc: Document, manifest: Map<String, ManifestItem>): List<SpineItem> {
        val spineItems = mutableListOf<SpineItem>()
        opfDoc.select("spine > itemref").forEach { itemRef ->
            val idRef = itemRef.attr("idref").trim()
            val manifestItem = manifest[idRef] ?: return@forEach
            if (itemRef.attr("linear").equals("no", ignoreCase = true)) return@forEach
            spineItems += SpineItem(
                index = spineItems.size,
                idRef = idRef,
                href = manifestItem.href,
                mediaType = manifestItem.mediaType
            )
        }
        return spineItems
    }

    private fun extractCover(
        zip: ZipFile,
        opfDoc: Document,
        manifest: Map<String, ManifestItem>,
        coverOutputDir: File,
        bookId: String
    ): String? {
        val epub3Cover = manifest.values.firstOrNull { item ->
            item.properties.split(Regex("\\s+")).contains("cover-image")
        }

        val epub2CoverId = opfDoc.selectFirst("metadata > meta[name=cover]")?.attr("content")?.trim()
        val epub2Cover = epub2CoverId?.let { manifest[it] }

        val heuristicCover = manifest.values.firstOrNull { item ->
            item.mediaType.startsWith("image/", ignoreCase = true) &&
                (item.id.contains("cover", ignoreCase = true) ||
                    item.href.contains("cover", ignoreCase = true))
        }

        val coverItem = epub3Cover ?: epub2Cover ?: heuristicCover ?: return null
        val entry = findZipEntry(zip, coverItem.href) ?: return null

        val extension = when {
            coverItem.mediaType.contains("png", ignoreCase = true) -> "png"
            coverItem.mediaType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }

        if (!coverOutputDir.exists()) coverOutputDir.mkdirs()
        val outputFile = File(coverOutputDir, "$bookId.$extension")

        zip.getInputStream(entry).use { input ->
            outputFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return outputFile.absolutePath
    }

    private fun parseToc(
        zip: ZipFile,
        opfDoc: Document,
        manifest: Map<String, ManifestItem>,
        spine: List<SpineItem>
    ): List<TocItem> {
        val spineIndexByHref = spine.associate { normalizeHrefKey(it.href) to it.index }

        val navItem = manifest.values.firstOrNull { item ->
            item.properties.split(Regex("\\s+")).contains("nav")
        }
        if (navItem != null) {
            val navXml = readEntryText(zip, navItem.href)
            if (navXml != null) {
                val items = parseEpub3Nav(navXml, parentDir(navItem.href), spineIndexByHref)
                if (items.isNotEmpty()) return items
            }
        }

        val ncxId = opfDoc.selectFirst("spine")?.attr("toc")?.trim()
        val ncxItem = ncxId?.let { manifest[it] }
            ?: manifest.values.firstOrNull { it.mediaType.equals("application/x-dtbncx+xml", ignoreCase = true) }
        if (ncxItem != null) {
            val ncxXml = readEntryText(zip, ncxItem.href)
            if (ncxXml != null) {
                val items = parseEpub2Ncx(ncxXml, parentDir(ncxItem.href), spineIndexByHref)
                if (items.isNotEmpty()) return items
            }
        }

        return spine.mapIndexed { idx, item ->
            TocItem(
                title = "Bagian ${idx + 1}",
                href = item.href,
                chapterIndex = idx,
                depth = 0
            )
        }
    }

    private fun parseEpub3Nav(
        navXhtml: String,
        navDir: String,
        spineIndexByHref: Map<String, Int>
    ): List<TocItem> {
        val doc = Jsoup.parse(navXhtml, "", Parser.xmlParser())
        val tocNav = doc.select("nav").firstOrNull { nav ->
            nav.attr("epub:type").contains("toc", ignoreCase = true) ||
                nav.attr("type").contains("toc", ignoreCase = true) ||
                nav.id().equals("toc", ignoreCase = true)
        } ?: doc.selectFirst("nav") ?: return emptyList()

        val result = mutableListOf<TocItem>()

        fun walkList(ol: Element, depth: Int) {
            ol.children().filter { it.normalName() == "li" }.forEach { li ->
                val anchor = li.children().firstOrNull { it.normalName() == "a" }
                if (anchor != null) {
                    val label = anchor.text().trim()
                    val rawHref = anchor.attr("href").trim()
                    if (label.isNotEmpty() && rawHref.isNotEmpty()) {
                        val (pathPart, fragment) = splitHrefAndFragment(rawHref)
                        val resolved = resolvePath(navDir, pathPart)
                        val chapterIndex = spineIndexByHref[normalizeHrefKey(resolved)] ?: -1
                        if (chapterIndex >= 0) {
                            result += TocItem(
                                title = label,
                                href = resolved,
                                fragment = fragment,
                                chapterIndex = chapterIndex,
                                depth = depth
                            )
                        }
                    }
                }
                li.children().filter { it.normalName() == "ol" }.forEach { subOl ->
                    walkList(subOl, depth + 1)
                }
            }
        }

        tocNav.children().filter { it.normalName() == "ol" }.forEach { walkList(it, 0) }
        return result
    }

    private fun parseEpub2Ncx(
        ncxXml: String,
        ncxDir: String,
        spineIndexByHref: Map<String, Int>
    ): List<TocItem> {
        val doc = Jsoup.parse(ncxXml, "", Parser.xmlParser())
        val navMap = doc.selectFirst("navMap") ?: return emptyList()
        val result = mutableListOf<TocItem>()

        fun walkNavPoint(navPoint: Element, depth: Int) {
            val label = navPoint.selectFirst("> navLabel > text")?.text()?.trim().orEmpty()
            val rawSrc = navPoint.selectFirst("> content")?.attr("src")?.trim().orEmpty()
            if (label.isNotEmpty() && rawSrc.isNotEmpty()) {
                val (pathPart, fragment) = splitHrefAndFragment(rawSrc)
                val resolved = resolvePath(ncxDir, pathPart)
                val chapterIndex = spineIndexByHref[normalizeHrefKey(resolved)] ?: -1
                if (chapterIndex >= 0) {
                    result += TocItem(
                        title = label,
                        href = resolved,
                        fragment = fragment,
                        chapterIndex = chapterIndex,
                        depth = depth
                    )
                }
            }
            navPoint.children().filter { it.normalName() == "navpoint" }.forEach { child ->
                walkNavPoint(child, depth + 1)
            }
        }

        navMap.children().filter { it.normalName() == "navpoint" }.forEach { walkNavPoint(it, 0) }
        return result
    }

    private fun estimateTotalWords(zip: ZipFile, spine: List<SpineItem>): Int {
        var total = 0
        for (item in spine) {
            val xhtml = readEntryText(zip, item.href) ?: continue
            val text = Jsoup.parse(xhtml, "", Parser.xmlParser()).selectFirst("body")?.text() ?: continue
            total += countWords(text)
        }
        return total
    }

    private fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("\\s+")).size
    }

    private fun readEntryText(zip: ZipFile, path: String): String? {
        val entry = findZipEntry(zip, path) ?: return null
        return zip.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun findZipEntry(zip: ZipFile, rawPath: String): ZipEntry? {
        val clean = rawPath.removePrefix("/")
        zip.getEntry(clean)?.let { return it }

        val decoded = runCatching { URLDecoder.decode(clean, "UTF-8") }.getOrDefault(clean)
        zip.getEntry(decoded)?.let { return it }

        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val candidate = entries.nextElement()
            if (candidate.name.equals(clean, ignoreCase = true) ||
                candidate.name.equals(decoded, ignoreCase = true)
            ) {
                return candidate
            }
        }
        return null
    }

    private fun parentDir(path: String): String {
        val idx = path.lastIndexOf('/')
        return if (idx >= 0) path.substring(0, idx + 1) else ""
    }

    private fun splitHrefAndFragment(href: String): Pair<String, String?> {
        val idx = href.indexOf('#')
        return if (idx >= 0) {
            href.substring(0, idx) to href.substring(idx + 1).takeIf { it.isNotBlank() }
        } else {
            href to null
        }
    }

    private fun resolvePath(baseDir: String, relativeHref: String): String {
        val combined = if (relativeHref.startsWith("/")) {
            relativeHref.removePrefix("/")
        } else {
            baseDir + relativeHref
        }
        return runCatching {
            URI("/$combined").normalize().path.removePrefix("/")
        }.getOrDefault(combined)
    }

    private fun normalizeHrefKey(href: String): String {
        val decoded = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
        return decoded.removePrefix("/").lowercase()
    }
}
