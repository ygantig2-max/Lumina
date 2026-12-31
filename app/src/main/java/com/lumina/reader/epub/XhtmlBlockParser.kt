package com.lumina.reader.epub

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.epub.model.FOOTNOTE_ANNOTATION_TAG
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import java.net.URI

data class ParsedXhtmlResult(
    val blocks: List<ContentBlock>,
    val footnotes: Map<String, String>,
    val externalFootnoteRefs: Set<String>
)

object XhtmlBlockParser {

    private val blockTags = setOf(
        "p", "div", "section", "article", "header", "footer", "main", "aside",
        "h1", "h2", "h3", "h4", "h5", "h6",
        "blockquote", "pre", "ul", "ol", "li", "hr", "figure", "figcaption", "table",
        "img", "svg"
    )

    private val ignoredTags = setOf("script", "style", "head", "title", "nav")

    fun parse(xhtml: String, chapterDir: String = ""): List<ContentBlock> {
        return parseWithFootnotes(xhtml, chapterDir).blocks
    }

    fun parseWithFootnotes(xhtml: String, chapterDir: String = ""): ParsedXhtmlResult {
        val doc = Jsoup.parse(xhtml, "", Parser.xmlParser())
        val body = doc.selectFirst("body") ?: doc
        val blocks = mutableListOf<ContentBlock>()
        val footnotes = LinkedHashMap<String, String>()
        val externalFootnoteRefs = LinkedHashSet<String>()
        var nextIndex = 0

        // Kumpulkan semua target ID catatan kaki dalam bab ini terlebih dahulu
        val referencedLocalIds = HashSet<String>()
        body.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            if (href.startsWith("#") && href.length > 1) {
                referencedLocalIds += href.substring(1)
            }
        }

        body.select("[id]").forEach { el ->
            val id = el.attr("id").trim()
            if (id.isEmpty()) return@forEach
            val epubType = el.attr("epub:type").lowercase()
            val role = el.attr("role").lowercase()
            val cls = el.attr("class").lowercase()
            val isExplicitFootnote = epubType.contains("footnote") ||
                epubType.contains("endnote") ||
                epubType.contains("rearnote") ||
                role.contains("footnote") ||
                cls.contains("footnote") ||
                cls.contains("endnote")
            if (isExplicitFootnote || id in referencedLocalIds) {
                val cleanText = el.text().replace(Regex("\\s+"), " ").trim()
                if (cleanText.isNotEmpty() && cleanText.length <= 2000) {
                    footnotes[id] = cleanText
                }
            }
        }

        fun addParagraph(text: AnnotatedString) {
            val cleaned = text.trimWhitespace()
            if (cleaned.text.isNotBlank()) {
                blocks += ContentBlock.Paragraph(index = nextIndex++, text = cleaned)
            }
        }

        fun addHeading(level: Int, text: AnnotatedString) {
            val cleaned = text.trimWhitespace()
            if (cleaned.text.isNotBlank()) {
                blocks += ContentBlock.Heading(index = nextIndex++, level = level, text = cleaned)
            }
        }

        fun addQuote(text: AnnotatedString) {
            val cleaned = text.trimWhitespace()
            if (cleaned.text.isNotBlank()) {
                blocks += ContentBlock.Quote(index = nextIndex++, text = cleaned)
            }
        }

        fun addListItem(marker: String, text: AnnotatedString, depth: Int) {
            val cleaned = text.trimWhitespace()
            if (cleaned.text.isNotBlank()) {
                blocks += ContentBlock.ListItem(
                    index = nextIndex++,
                    marker = marker,
                    text = cleaned,
                    depth = depth.coerceIn(0, 3)
                )
            }
        }

        fun addImage(rawSrc: String, alt: String?) {
            val trimmed = rawSrc.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("data:", ignoreCase = true)) return
            val resolved = resolvePath(chapterDir, trimmed.substringBefore('#'))
            blocks += ContentBlock.Image(
                index = nextIndex++,
                entryPath = resolved,
                altText = alt?.trim()?.takeIf { it.isNotBlank() }
            )
        }

        fun extractSvgImages(svgElement: Element) {
            val images = svgElement.select("image")
            images.forEach { img ->
                val href = img.attr("xlink:href").ifBlank {
                    img.attr("href").ifBlank {
                        img.attributes().firstOrNull { it.key.endsWith(":href") }?.value.orEmpty()
                    }
                }
                if (href.isNotBlank()) {
                    addImage(href, svgElement.attr("aria-label"))
                }
            }
        }

        fun walkList(listElement: Element, depth: Int) {
            val isOrdered = listElement.normalName() == "ol"
            var itemNumber = listElement.attr("start").toIntOrNull() ?: 1
            listElement.children().forEach { child ->
                when (child.normalName()) {
                    "li" -> {
                        val marker = if (isOrdered) "${itemNumber++}." else "•"
                        val nestedLists = child.children().filter {
                            it.normalName() == "ul" || it.normalName() == "ol"
                        }
                        if (nestedLists.isEmpty()) {
                            addListItem(
                                marker = marker,
                                text = extractInlineNodes(child.childNodes(), chapterDir, externalFootnoteRefs),
                                depth = depth
                            )
                        } else {
                            val directNodes = child.childNodes().filterNot {
                                it is Element && (it.normalName() == "ul" || it.normalName() == "ol")
                            }
                            addListItem(
                                marker = marker,
                                text = extractInlineNodes(directNodes, chapterDir, externalFootnoteRefs),
                                depth = depth
                            )
                            nestedLists.forEach { nested -> walkList(nested, depth + 1) }
                        }
                    }
                    "ul", "ol" -> walkList(child, depth + 1)
                }
            }
        }

        fun walkElement(element: Element) {
            val tag = element.normalName()
            if (tag in ignoredTags) return

            // Sembunyikan <aside epub:type="footnote"> dari aliran baca utama karena tampil sebagai popup
            if (tag == "aside") {
                val epubType = element.attr("epub:type").lowercase()
                val role = element.attr("role").lowercase()
                if (epubType.contains("footnote") || role.contains("footnote")) {
                    return
                }
            }

            when (tag) {
                "img" -> {
                    val src = element.attr("src").ifBlank { element.attr("xlink:href") }
                    addImage(src, element.attr("alt"))
                }
                "svg" -> {
                    extractSvgImages(element)
                }
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    val level = tag.substring(1).toIntOrNull() ?: 2
                    addHeading(level, extractInlineNodes(element.childNodes(), chapterDir, externalFootnoteRefs))
                }
                "p", "figcaption", "pre" -> {
                    val nestedImages = element.select("img, svg")
                    if (nestedImages.isNotEmpty()) {
                        val looseNodes = mutableListOf<Node>()
                        fun flushLoose() {
                            if (looseNodes.isNotEmpty()) {
                                addParagraph(extractInlineNodes(looseNodes, chapterDir, externalFootnoteRefs))
                                looseNodes.clear()
                            }
                        }
                        element.childNodes().forEach { child ->
                            if (child is Element && (child.normalName() == "img" || child.normalName() == "svg")) {
                                flushLoose()
                                walkElement(child)
                            } else {
                                looseNodes += child
                            }
                        }
                        flushLoose()
                    } else {
                        addParagraph(extractInlineNodes(element.childNodes(), chapterDir, externalFootnoteRefs))
                    }
                }
                "blockquote" -> {
                    val quoteParts = element.select("> p")
                    if (quoteParts.isNotEmpty()) {
                        quoteParts.forEach { p ->
                            addQuote(extractInlineNodes(p.childNodes(), chapterDir, externalFootnoteRefs))
                        }
                    } else {
                        addQuote(extractInlineNodes(element.childNodes(), chapterDir, externalFootnoteRefs))
                    }
                }
                "hr" -> {
                    blocks += ContentBlock.Divider(index = nextIndex++)
                }
                "ul", "ol" -> {
                    walkList(element, depth = 0)
                }
                "div", "section", "article", "main", "aside", "header", "footer", "figure", "body" -> {
                    val hasBlockChildren = element.children().any { it.normalName() in blockTags }
                    if (!hasBlockChildren) {
                        addParagraph(extractInlineNodes(element.childNodes(), chapterDir, externalFootnoteRefs))
                    } else {
                        val looseInlineNodes = mutableListOf<Node>()
                        fun flushLooseInline() {
                            if (looseInlineNodes.isNotEmpty()) {
                                addParagraph(extractInlineNodes(looseInlineNodes, chapterDir, externalFootnoteRefs))
                                looseInlineNodes.clear()
                            }
                        }

                        element.childNodes().forEach { child ->
                            if (child is Element && child.normalName() in blockTags) {
                                flushLooseInline()
                                walkElement(child)
                            } else {
                                looseInlineNodes += child
                            }
                        }
                        flushLooseInline()
                    }
                }
                else -> {
                    val hasBlockChildren = element.children().any { it.normalName() in blockTags }
                    if (hasBlockChildren) {
                        element.children().forEach { walkElement(it) }
                    } else {
                        addParagraph(extractInlineNodes(element.childNodes(), chapterDir, externalFootnoteRefs))
                    }
                }
            }
        }

        walkElement(body)
        return ParsedXhtmlResult(
            blocks = blocks,
            footnotes = footnotes,
            externalFootnoteRefs = externalFootnoteRefs
        )
    }

    private fun extractInlineNodes(
        nodes: List<Node>,
        chapterDir: String,
        externalFootnoteRefs: MutableSet<String>
    ): AnnotatedString {
        return buildAnnotatedString {
            var lastEndedWithSpace = true

            fun appendNormalized(
                raw: String,
                bold: Boolean,
                italic: Boolean,
                sup: Boolean,
                sub: Boolean,
                footnoteKey: String?
            ) {
                val collapsed = raw.replace(Regex("\\s+"), " ")
                if (collapsed.isEmpty()) return

                val toAppend = if (lastEndedWithSpace && collapsed.startsWith(" ")) {
                    collapsed.drop(1)
                } else {
                    collapsed
                }
                if (toAppend.isEmpty()) return

                val start = length
                append(toAppend)
                val end = length

                val hasAnyStyle = bold || italic || sup || sub || footnoteKey != null
                if (hasAnyStyle) {
                    addStyle(
                        SpanStyle(
                            fontWeight = if (bold || footnoteKey != null) FontWeight.Bold else null,
                            fontStyle = if (italic) FontStyle.Italic else null,
                            fontSize = if (sup || sub) 0.72.em else androidx.compose.ui.unit.TextUnit.Unspecified,
                            baselineShift = when {
                                sup -> BaselineShift.Superscript
                                sub -> BaselineShift.Subscript
                                else -> null
                            },
                            textDecoration = if (footnoteKey != null) TextDecoration.Underline else null
                        ),
                        start,
                        end
                    )
                }
                if (footnoteKey != null) {
                    addStringAnnotation(
                        tag = FOOTNOTE_ANNOTATION_TAG,
                        annotation = footnoteKey,
                        start = start,
                        end = end
                    )
                }
                lastEndedWithSpace = toAppend.endsWith(" ") || toAppend.endsWith("\n")
            }

            fun resolveFootnoteKey(anchor: Element, insideSup: Boolean): String? {
                val rawHref = anchor.attr("href").trim()
                if (rawHref.isEmpty() || rawHref.startsWith("http", ignoreCase = true) || rawHref.startsWith("mailto:", ignoreCase = true)) {
                    return null
                }
                val epubType = anchor.attr("epub:type").lowercase()
                val role = anchor.attr("role").lowercase()
                val linkText = anchor.text().trim()
                val isNoteref = epubType.contains("noteref") ||
                    role.contains("noteref") ||
                    (rawHref.contains("#") && (insideSup || linkText.length <= 5))
                if (!isNoteref) return null

                return if (rawHref.startsWith("#")) {
                    rawHref.substring(1).takeIf { it.isNotBlank() }
                } else if (rawHref.contains("#")) {
                    val filePart = resolvePath(chapterDir, rawHref.substringBefore('#'))
                    val fragPart = rawHref.substringAfter('#').trim()
                    if (fragPart.isNotEmpty()) {
                        val key = "$filePart#$fragPart"
                        externalFootnoteRefs += key
                        key
                    } else null
                } else {
                    null
                }
            }

            fun traverse(
                node: Node,
                bold: Boolean,
                italic: Boolean,
                sup: Boolean,
                sub: Boolean,
                footnoteKey: String?
            ) {
                when (node) {
                    is TextNode -> appendNormalized(node.wholeText, bold, italic, sup, sub, footnoteKey)
                    is Element -> {
                        val tag = node.normalName()
                        if (tag in ignoredTags || tag == "img" || tag == "svg") return
                        if (tag == "br") {
                            append("\n")
                            lastEndedWithSpace = true
                            return
                        }

                        val inlineStyle = node.attr("style").lowercase()
                        val nextBold = bold ||
                            tag == "b" ||
                            tag == "strong" ||
                            inlineStyle.contains("font-weight:bold") ||
                            inlineStyle.contains("font-weight: bold") ||
                            inlineStyle.contains("font-weight:700") ||
                            inlineStyle.contains("font-weight: 700")
                        val nextItalic = italic ||
                            tag == "i" ||
                            tag == "em" ||
                            tag == "cite" ||
                            inlineStyle.contains("font-style:italic") ||
                            inlineStyle.contains("font-style: italic")
                        val nextSup = sup || tag == "sup"
                        val nextSub = sub || tag == "sub"
                        val nextFootnote = footnoteKey ?: if (tag == "a") resolveFootnoteKey(node, nextSup) else null

                        node.childNodes().forEach { child ->
                            traverse(child, nextBold, nextItalic, nextSup, nextSub, nextFootnote)
                        }
                    }
                }
            }

            nodes.forEach { traverse(it, bold = false, italic = false, sup = false, sub = false, footnoteKey = null) }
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

    private fun AnnotatedString.trimWhitespace(): AnnotatedString {
        if (text.isEmpty()) return this
        var start = 0
        var end = text.length
        while (start < end && text[start].isWhitespace()) start++
        while (end > start && text[end - 1].isWhitespace()) end--
        if (start == 0 && end == text.length) return this
        if (start >= end) return AnnotatedString("")
        return subSequence(start, end)
    }
}
