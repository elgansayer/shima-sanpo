package com.elgansayer.shimasanpo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.spi.ToolProvider
import javax.xml.parsers.DocumentBuilderFactory

/**
 * This module is plain Kotlin, so Android's lint does not compare its calls with minSdk, and a call that
 * a newer Java has compiles here and ends the app on an older phone. This reads the compiled classes and
 * looks up every call to `java.*` in the SDK's own table of API levels.
 */
class AndroidCallsTest {
    private class Known(val since: Double, val members: Map<String, Double>, val parents: List<String>)

    private fun table(file: File): Map<String, Known> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        fun Element.children() = generateSequence(firstChild) { it.nextSibling }.filterIsInstance<Element>()
        return root.children().filter { it.tagName == "class" }.associate { c ->
            val since = c.getAttribute("since").toDoubleOrNull() ?: 1.0
            c.getAttribute("name") to Known(
                since,
                c.children().filter { it.tagName == "method" || it.tagName == "field" }
                    // A return type that only got narrower (ByteBuffer.clear) is rewritten by the Android compiler.
                    .associate { it.getAttribute("name").substringBefore(")") to (it.getAttribute("since").toDoubleOrNull() ?: since) },
                c.children().filter { it.tagName == "extends" || it.tagName == "implements" }.map { it.getAttribute("name") }.toList(),
            )
        }
    }

    /** The first API level with [member], own or inherited, or null when no Android has it. */
    private fun Map<String, Known>.since(owner: String, member: String): Double? {
        val known = this[owner] ?: return null
        val inherited = known.parents.mapNotNull { since(it, member) }
        return (listOfNotNull(known.members[member]) + inherited).minOrNull()?.let { maxOf(it, known.since) }
    }

    @Test fun everyCallExistsOnTheOldestPhone() {
        val versions = System.getProperty("ri.apiVersions").orEmpty()
        assumeTrue("needs the Android SDK", versions.isNotEmpty())
        val known = table(File(versions))
        assertEquals("the table is read", 33.0, known.since("java/net/URLEncoder", "encode(Ljava/lang/String;Ljava/nio/charset/Charset;")!!, 0.0)

        val classes = File(System.getProperty("ri.classesDir")).walk().filter { it.extension == "class" }.map { it.path }.toList()
        val javap = ToolProvider.findFirst("javap").get()
        val call = Regex("""// (?:Interface)?(?:Method|Field) (java/[\w/$]+)\."?([\w<>$]+)"?:(\S+)""")
        var calls = 0
        val missing = sortedSetOf<String>()
        for (part in classes.chunked(200)) {
            val out = StringWriter()
            javap.run(PrintWriter(out), PrintWriter(StringWriter()), "-p", "-c", *part.toTypedArray())
            for (m in call.findAll(out.toString())) {
                val (owner, name, type) = m.destructured
                calls++
                val since = known.since(owner, if (type.startsWith("(")) name + type.substringBefore(")") else name)
                if (since == null || since > MIN_SDK) missing += "$owner.$name$type (API ${since ?: "none"})"
            }
        }
        assertTrue("the classes are read", calls > 1000)
        assertEquals("calls that Android 8 does not have", emptySet<String>(), missing)
    }

    private companion object { const val MIN_SDK = 26.0 }
}
