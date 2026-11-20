package bi.mwalimu.education.documents.parser

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

internal object ZipEntries {
    private const val MAX_ENTRIES = 10_000
    private const val MAX_ENTRY_BYTES = 50L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 200L * 1024L * 1024L

    fun read(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        var count = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                count += 1
                if (count > MAX_ENTRIES) throw DocumentParseException("Archive ZIP : trop d'entrées.")
                val name = entry.name
                if (name.startsWith("/") || name.contains("..") || name.contains('\\')) {
                    throw DocumentParseException("Archive ZIP : entrée dangereuse $name")
                }
                if (!entry.isDirectory) {
                    val data = zip.readNBytes(MAX_ENTRY_BYTES.toInt() + 1)
                    if (data.size > MAX_ENTRY_BYTES) {
                        throw DocumentParseException("Archive ZIP : entrée trop volumineuse $name")
                    }
                    total += data.size
                    if (total > MAX_TOTAL_BYTES) {
                        throw DocumentParseException("Archive ZIP : contenu décompressé trop volumineux.")
                    }
                    if (entries.put(name, data) != null) {
                        throw DocumentParseException("Archive ZIP : entrée dupliquée $name")
                    }
                }
                entry = zip.nextEntry
            }
        }
        return entries
    }
}

internal object Xml {
    fun parse(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isXIncludeAware = false
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        val builder = factory.newDocumentBuilder()
        builder.setErrorHandler(null)
        return builder.parse(ByteArrayInputStream(bytes))
    }

    fun children(element: Element, localName: String? = null): List<Element> {
        val result = mutableListOf<Element>()
        val nodes = element.childNodes
        for (index in 0 until nodes.length) {
            val node = nodes.item(index)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val child = node as Element
                if (localName == null || child.localName == localName || child.tagName == localName) {
                    result += child
                }
            }
        }
        return result
    }

    fun descendants(element: Element, localName: String): List<Element> {
        val result = mutableListOf<Element>()
        val nodes = element.getElementsByTagNameNS("*", localName)
        for (index in 0 until nodes.length) {
            result += nodes.item(index) as Element
        }
        if (result.isEmpty()) {
            val fallback = element.getElementsByTagName(localName)
            for (index in 0 until fallback.length) {
                result += fallback.item(index) as Element
            }
        }
        return result
    }

    fun firstDescendant(element: Element, localName: String): Element? = descendants(element, localName).firstOrNull()

    fun attr(element: Element, name: String): String? {
        val direct = element.getAttribute(name)
        if (direct.isNotBlank()) return direct
        val namespaced = element.getAttributeNS("*", name)
        return namespaced.ifBlank { null }
    }
}
