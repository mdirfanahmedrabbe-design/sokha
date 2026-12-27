package com.irfan.sokha.link

object LinkTextExtractor {

    fun extract(html: String): String = extractReadableText(html)

    fun extractText(html: String): String = extractReadableText(html)

    fun extractReadableText(html: String): String {
        if (html.isBlank()) return ""
        var s = html
        // Remove non-content blocks.
        s = removeTag(s, "script")
        s = removeTag(s, "style")
        s = removeTag(s, "noscript")
        s = removeTag(s, "nav")
        s = removeTag(s, "header")
        s = removeTag(s, "footer")
        s = removeTag(s, "aside")
        s = removeTag(s, "form") // keep form fields separately; body text excludes form chrome
        // Remove HTML comments.
        s = s.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), " ")
        // Strip remaining tags.
        s = s.replace(Regex("<[^>]+>"), " ")
        // Decode common entities.
        s = decodeEntities(s)
        // Collapse whitespace.
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    fun formFields(html: String): List<String> {
        if (html.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        val inputRegex = Regex("<(input|textarea|select)\\b[^>]*>", RegexOption.IGNORE_CASE)
        for (m in inputRegex.findAll(html)) {
            val tag = m.value
            val name = attr(tag, "name").ifBlank { attr(tag, "id") }
            val placeholder = attr(tag, "placeholder")
            val type = attr(tag, "type")
            val label = listOf(name, placeholder, type).filter { it.isNotBlank() }.joinToString(" - ")
            if (label.isNotBlank()) out.add(label)
        }
        return out.distinct()
    }

    fun title(html: String): String {
        val lower = html.lowercase()
        val start = lower.indexOf("<title")
        if (start < 0) return ""
        val gt = html.indexOf('>', start)
        if (gt < 0) return ""
        val end = lower.indexOf("</title>", gt)
        if (end < 0) return ""
        val raw = html.substring(gt + 1, end)
        return decodeEntities(raw.trim()).replace(Regex("\\s+"), " ").trim()
    }

    private fun removeTag(s: String, tag: String): String =
        s.replace(Regex("<$tag\\b[^>]*>.*?</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")

    private fun attr(tag: String, name: String): String {
        val m = Regex("$name\\s*=\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(tag)
            ?: Regex("$name\\s*=\\s*'([^']*)'", RegexOption.IGNORE_CASE).find(tag)
        return m?.groupValues?.get(1)?.trim().orEmpty()
    }

    private fun decodeEntities(s: String): String {
        var r = s
        val map = mapOf(
            "&nbsp;" to " ",
            "&amp;" to "&",
            "&lt;" to "<",
            "&gt;" to ">",
            "&quot;" to "\"",
            "&#39;" to "'",
            "&apos;" to "'",
        )
        for ((k, v) in map) r = r.replace(k, v, ignoreCase = true)
        r = r.replace(Regex("&#(\\d+);")) { m ->
            val code = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            code.toChar().toString()
        }
        return r
    }
}
