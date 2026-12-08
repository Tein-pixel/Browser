package com.browser.trow.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionImporterTest {
    private val importer = ExtensionImporter()

    @Test
    fun parsesUserscriptMetadataAndRunAt() {
        val source = """
            // ==UserScript==
            // @name Trow sample
            // @version 1.4.2
            // @match https://example.com/*
            // @exclude https://example.com/private/*
            // @run-at document-start
            // ==/UserScript==
            console.log("Trow test");
        """.trimIndent()

        val result = importer.parse("sample.user.js", source.toByteArray(Charsets.UTF_8))

        assertEquals("Trow sample", result.name)
        assertEquals("1.4.2", result.version)
        assertEquals("userscript", result.format)
        assertEquals(listOf("https://example.com/*"), result.scripts.single().matches)
        assertEquals(listOf("https://example.com/private/*"), result.scripts.single().excludes)
        assertEquals("document_start", result.scripts.single().runAt)
        assertTrue(result.scripts.single().source.contains("console.log"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserscriptWithoutMetadataHeader() {
        importer.parse("broken.user.js", "console.log('missing header')".toByteArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserscriptWithoutMatchRule() {
        val source = """
            // ==UserScript==
            // @name Missing match
            // ==/UserScript==
            console.log("not installed");
        """.trimIndent()
        importer.parse("missing-match.user.js", source.toByteArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedImportBeforeParsing() {
        importer.parse("large.user.js", ByteArray(8 * 1024 * 1024 + 1))
    }
}
