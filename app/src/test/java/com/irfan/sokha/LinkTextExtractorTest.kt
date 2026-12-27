package com.irfan.sokha

import com.irfan.sokha.link.LinkTextExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTextExtractorTest {

    @Test
    fun stripsScriptsAndMenus() {
        val html = """
            <html><head><title>টেস্ট পেজ</title><script>alert('x')</script><style>.a{}</style></head>
            <body><nav>মেনু আইটেম</nav><header>শিরোনাম</header><main><p>এটি মূল লেখা।</p></main><footer>ফুটার</footer></body></html>
        """.trimIndent()
        val text = LinkTextExtractor.extract(html)
        assertTrue(text.contains("এটি মূল লেখা।"))
        assertFalse(text.contains("alert"))
        assertFalse(text.contains("মেনু আইটেম"))
        assertFalse(text.contains("ফুটার"))
    }

    @Test
    fun extractsTitle() {
        val html = "<html><head><title>My Title</title></head><body><p>body</p></body></html>"
        assertEquals("My Title", LinkTextExtractor.title(html))
    }

    @Test
    fun formFields() {
        val html = "<form><input name=\"email\" placeholder=\"ইমেইল\" type=\"text\"/><textarea name=\"msg\"></textarea></form>"
        val fields = LinkTextExtractor.formFields(html)
        assertTrue(fields.any { it.contains("email") })
    }
}
