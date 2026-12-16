package com.dim.android.market.data

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/**
 * Lightweight, dependency-free XLSX workbook parser built on standard
 * ZipInputStream and SAXParserFactory (works on Android and local JVM tests).
 * Extracts cell strings row-by-row from all worksheet XML files.
 */
object XlsxSheetParser {

  fun parseAllRows(xlsxBytes: ByteArray): List<List<String>> {
    var sharedStringsXml: ByteArray? = null
    val sheetEntries = linkedMapOf<String, ByteArray>()

    ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        val name = entry.name
        if (!entry.isDirectory) {
          when {
            name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
              sharedStringsXml = zis.readBytes()
            }
            name.startsWith("xl/worksheets/sheet", ignoreCase = true) &&
              name.endsWith(".xml", ignoreCase = true) -> {
              sheetEntries[name] = zis.readBytes()
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) }.orEmpty()
    val allRows = mutableListOf<List<String>>()
    for ((_, sheetBytes) in sheetEntries.entries.sortedBy { it.key }) {
      allRows.addAll(parseWorksheet(sheetBytes, sharedStrings))
    }
    return allRows
  }

  private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
    val strings = mutableListOf<String>()
    val saxParser = SAXParserFactory.newInstance().apply { isNamespaceAware = false }.newSAXParser()
    saxParser.parse(
      ByteArrayInputStream(xmlBytes),
      object : DefaultHandler() {
        private var insideSi = false
        private var insideText = false
        private val current = StringBuilder()

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
          when (stripPrefix(qName)) {
            "si" -> {
              insideSi = true
              current.clear()
            }
            "t" -> if (insideSi) insideText = true
          }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
          if (insideSi && insideText && ch != null) {
            current.append(ch, start, length)
          }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
          when (stripPrefix(qName)) {
            "t" -> insideText = false
            "si" -> {
              if (insideSi) {
                strings.add(current.toString())
                insideSi = false
              }
            }
          }
        }
      },
    )
    return strings
  }

  private fun parseWorksheet(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val saxParser = SAXParserFactory.newInstance().apply { isNamespaceAware = false }.newSAXParser()
    saxParser.parse(
      ByteArrayInputStream(xmlBytes),
      object : DefaultHandler() {
        private var currentRow: MutableList<String>? = null
        private var cellType: String? = null
        private var cellColIndex = -1
        private var captureValue = false
        private var captureInlineText = false
        private val valueBuf = StringBuilder()

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
          when (stripPrefix(qName)) {
            "row" -> currentRow = mutableListOf()
            "c" -> {
              cellType = attributes?.getValue("t")
              cellColIndex = columnIndexFromRef(attributes?.getValue("r"))
              valueBuf.clear()
            }
            "v" -> {
              captureValue = true
              valueBuf.clear()
            }
            "t" -> {
              if (cellType == "inlineStr") {
                captureInlineText = true
              }
            }
          }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
          if ((captureValue || captureInlineText) && ch != null) {
            valueBuf.append(ch, start, length)
          }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
          when (stripPrefix(qName)) {
            "v" -> {
              if (captureValue) {
                val rawVal = valueBuf.toString()
                val resolved =
                  if (cellType == "s") {
                    rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                  } else {
                    rawVal
                  }
                currentRow?.let { putCell(it, cellColIndex, resolved) }
                captureValue = false
              }
            }
            "t" -> captureInlineText = false
            "c" -> {
              if (cellType == "inlineStr" && valueBuf.isNotEmpty()) {
                currentRow?.let { putCell(it, cellColIndex, valueBuf.toString()) }
              }
              cellType = null
              cellColIndex = -1
              valueBuf.clear()
            }
            "row" -> {
              currentRow?.let { row ->
                if (row.any { it.isNotBlank() }) {
                  rows.add(row)
                }
              }
              currentRow = null
            }
          }
        }
      },
    )
    return rows
  }

  private fun putCell(row: MutableList<String>, colIndex: Int, value: String) {
    if (colIndex < 0) {
      row.add(value)
      return
    }
    while (row.size <= colIndex) {
      row.add("")
    }
    row[colIndex] = value
  }

  private fun columnIndexFromRef(cellRef: String?): Int {
    if (cellRef.isNullOrBlank()) return -1
    var col = 0
    for (ch in cellRef) {
      if (ch in 'A'..'Z') {
        col = col * 26 + (ch - 'A' + 1)
      } else if (ch in 'a'..'z') {
        col = col * 26 + (ch - 'a' + 1)
      } else {
        break
      }
    }
    return if (col > 0) col - 1 else -1
  }

  private fun stripPrefix(rawName: String?): String {
    if (rawName == null) return ""
    val colon = rawName.indexOf(':')
    return if (colon >= 0) rawName.substring(colon + 1) else rawName
  }
}
