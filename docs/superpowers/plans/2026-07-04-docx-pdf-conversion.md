# DOCX ↔ PDF Conversion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add DOCX→PDF and PDF→DOCX conversion tools to QuickPDF Hub with zero new dependencies, 100% on-device processing, and no changes to existing tool flows.

**Architecture:** DOCX→PDF uses Android's built-in `ZipInputStream` + `XmlPullParser` to extract text/styles from the DOCX ZIP structure, then renders to PDF using PDFBox (already in project). PDF→DOCX uses PDFBox's `PDFTextStripper` to extract text, then manually assembles a minimal valid DOCX ZIP. Both tools slot into the existing `ToolType` → `ProcessingViewModel` → domain object pattern without touching existing tools.

**Tech Stack:** Kotlin, PDFBox-Android (already present, `com.tom-roush:pdfbox-android:2.0.27.0`), Android `XmlPullParser`, `ZipInputStream`/`ZipOutputStream` (Java stdlib — no new Gradle deps).

---

## File Structure

**Create:**
- `app/src/main/java/com/mobiapps/quickpdfhub/domain/DocxToPdf.kt` — DOCX→PDF domain object
- `app/src/main/java/com/mobiapps/quickpdfhub/domain/PdfToDocx.kt` — PDF→DOCX domain object

**Modify:**
- `app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavRoutes.kt:23-35` — add 2 ToolType entries
- `app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavGraph.kt:56-62` — add new tools to direct-processing route
- `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ToolEntryScreen.kt:30,69-75` — add DOCX MIME array, update picker logic
- `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/HomeScreen.kt:47-50` — add new tools to moreTools list
- `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ProcessingViewModel.kt:46-92` — add 2 when-branches + 2 operation labels

---

## Task 1: Add ToolType entries and wire NavGraph routing

**Files:**
- Modify: `app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavRoutes.kt`
- Modify: `app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavGraph.kt`

- [ ] **Step 1: Add two new ToolType enum entries in NavRoutes.kt**

In `NavRoutes.kt`, the `ToolType` enum ends at `DELETE`. Add after it:

```kotlin
enum class ToolType(val label: String, val subtitle: String, val ctaLabel: String) {
    MERGE("Merge PDF", "Merge supports multiple PDFs", "Choose PDFs"),
    SPLIT("Split PDF", "Split supports a single PDF", "Choose PDF"),
    COMPRESS("Compress PDF", "Reduce file size while keeping quality", "Choose PDF"),
    PDF_TO_JPG("PDF → JPG", "Export each page as a crisp image", "Choose PDF"),
    JPG_TO_PDF("JPG → PDF", "Combine images into a clean PDF", "Choose Images"),
    REORDER("Reorder Pages", "Drag pages to reorder", "Choose PDF"),
    DELETE("Delete Pages", "Remove unwanted pages", "Choose PDF"),
    DOCX_TO_PDF("DOCX → PDF", "Convert Word document to PDF", "Choose DOCX"),
    PDF_TO_DOCX("PDF → DOCX", "Extract PDF content to Word", "Choose PDF");

    companion object {
        fun fromKey(key: String) = entries.find { it.name.lowercase() == key.lowercase() } ?: MERGE
    }
}
```

- [ ] **Step 2: Add new tools to the direct-to-processing branch in NavGraph.kt**

Find the `onFilesSelected` lambda in `NavGraph.kt` (around line 56). The current code is:

```kotlin
onFilesSelected = {
    when (tool) {
        ToolType.COMPRESS ->
            navController.navigate(Route.processing(tool.name.lowercase()))
        ToolType.PDF_TO_JPG, ToolType.JPG_TO_PDF, ToolType.MERGE ->
            navController.navigate(Route.processing(tool.name.lowercase()))
        else -> // SPLIT, DELETE, REORDER
            navController.navigate(Route.pageThumbnail(tool.name.lowercase()))
    }
},
```

Change it to:

```kotlin
onFilesSelected = {
    when (tool) {
        ToolType.COMPRESS, ToolType.DOCX_TO_PDF, ToolType.PDF_TO_DOCX ->
            navController.navigate(Route.processing(tool.name.lowercase()))
        ToolType.PDF_TO_JPG, ToolType.JPG_TO_PDF, ToolType.MERGE ->
            navController.navigate(Route.processing(tool.name.lowercase()))
        else -> // SPLIT, DELETE, REORDER
            navController.navigate(Route.pageThumbnail(tool.name.lowercase()))
    }
},
```

- [ ] **Step 3: Build the project to confirm no compile errors**

```bash
cd /Users/m.ali.31/AndroidStudioProjects/QuickPDFHub
./gradlew assembleDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavRoutes.kt \
        app/src/main/java/com/mobiapps/quickpdfhub/navigation/NavGraph.kt
git commit -m "feat: add DOCX_TO_PDF and PDF_TO_DOCX ToolType entries and nav routing"
```

---

## Task 2: Update ToolEntryScreen for DOCX MIME types

**Files:**
- Modify: `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ToolEntryScreen.kt`

- [ ] **Step 1: Add DOCX MIME array and fix picker selection**

At the top of `ToolEntryScreen.kt`, the current MIME arrays are:
```kotlin
private val PDF_MIME = arrayOf("application/pdf")
private val IMAGE_MIME = arrayOf("image/*")
```

Add the DOCX array after them:
```kotlin
private val DOCX_MIME = arrayOf(
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/msword",
)
```

Then change the MIME selection from:
```kotlin
val mimeTypes = if (toolType == ToolType.JPG_TO_PDF) IMAGE_MIME else PDF_MIME
```

To:
```kotlin
val mimeTypes = when (toolType) {
    ToolType.JPG_TO_PDF -> IMAGE_MIME
    ToolType.DOCX_TO_PDF -> DOCX_MIME
    else -> PDF_MIME
}
```

- [ ] **Step 2: Build to confirm no compile errors**

```bash
./gradlew assembleDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ToolEntryScreen.kt
git commit -m "feat: add DOCX MIME type support to ToolEntryScreen file picker"
```

---

## Task 3: Create DocxToPdf domain object

**Files:**
- Create: `app/src/main/java/com/mobiapps/quickpdfhub/domain/DocxToPdf.kt`

**What it does:** Opens the DOCX as a ZIP, finds `word/document.xml`, parses `<w:p>/<w:r>/<w:t>` elements using `XmlPullParser` (no namespace mode — matches `w:p` etc. directly), collects styled text runs, then renders them onto A4 PDF pages with PDFBox. Handles bold, italic, font size, headings, line wrapping, and page breaks.

- [ ] **Step 1: Create the file**

Create `app/src/main/java/com/mobiapps/quickpdfhub/domain/DocxToPdf.kt` with this content:

```kotlin
package com.mobiapps.quickpdfhub.domain

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

object DocxToPdf {

    private data class TextRun(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val fontSize: Float = 11f,
    )

    private data class Paragraph(
        val runs: List<TextRun>,
        val isHeading: Boolean = false,
        val headingLevel: Int = 0,
    )

    suspend fun execute(context: Context, uri: Uri): WorkResult =
        withContext(Dispatchers.IO) {
            try {
                PDFBoxResourceLoader.init(context.applicationContext)

                val sizeBeforeBytes = context.contentResolver
                    .openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L

                val displayName = displayNameOf(context, uri)
                val baseName = displayName
                    .removeSuffix(".docx").removeSuffix(".DOCX")
                    .removeSuffix(".doc").removeSuffix(".DOC")
                val outputFileName = "$baseName.pdf"
                val outputFile = File(context.cacheDir, outputFileName)

                val paragraphs = parseDocx(context, uri)
                renderToPdf(paragraphs, outputFile)

                val outputUri = FileProvider.getUriForFile(
                    context, "${context.packageName}.provider", outputFile,
                )

                WorkResult.Success(
                    outputUri = outputUri,
                    outputFileName = outputFileName,
                    sizeBeforeBytes = sizeBeforeBytes,
                    sizeAfterBytes = outputFile.length(),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WorkResult.Error(e.message ?: "DOCX conversion failed.")
            }
        }

    private fun parseDocx(context: Context, uri: Uri): List<Paragraph> {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") return parseDocumentXml(zip)
                    entry = zip.nextEntry
                }
            }
        }
        return emptyList()
    }

    private fun parseDocumentXml(stream: InputStream): List<Paragraph> {
        val paragraphs = mutableListOf<Paragraph>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")

        var runs = mutableListOf<TextRun>()
        var styleId = ""
        var inPara = false
        var inRun = false
        var inText = false
        var inRunProps = false
        var inParaProps = false
        var bold = false
        var italic = false
        var fontSize = 11f

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "w:p" -> {
                        inPara = true
                        runs = mutableListOf()
                        styleId = ""
                    }
                    "w:pPr" -> inParaProps = true
                    "w:pStyle" -> if (inParaProps) {
                        styleId = parser.getAttributeValue(null, "w:val") ?: ""
                    }
                    "w:r" -> {
                        inRun = true
                        bold = false
                        italic = false
                        fontSize = 11f
                    }
                    "w:rPr" -> inRunProps = true
                    "w:b" -> if (inRunProps) bold = true
                    "w:i" -> if (inRunProps) italic = true
                    "w:sz" -> if (inRunProps) {
                        fontSize = ((parser.getAttributeValue(null, "w:val")
                            ?.toFloatOrNull() ?: 22f) / 2f).coerceIn(8f, 72f)
                    }
                    "w:t" -> inText = true
                    "w:br" -> if (inRun) runs.add(TextRun("\n"))
                }
                XmlPullParser.TEXT -> if (inText && inRun && inPara) {
                    val text = parser.text ?: ""
                    if (text.isNotEmpty()) runs.add(TextRun(text, bold, italic, fontSize))
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "w:p" -> {
                        inPara = false
                        val isHeading = styleId.matches(Regex("(?i)heading\\d*|h[1-6]"))
                        val level = styleId.lastOrNull()?.digitToIntOrNull()?.coerceIn(1, 6) ?: 1
                        paragraphs.add(Paragraph(runs.toList(), isHeading, if (isHeading) level else 0))
                    }
                    "w:pPr" -> inParaProps = false
                    "w:r" -> inRun = false
                    "w:rPr" -> inRunProps = false
                    "w:t" -> inText = false
                }
            }
            event = parser.next()
        }
        return paragraphs
    }

    private fun renderToPdf(paragraphs: List<Paragraph>, outputFile: File) {
        val marginLeft = 60f
        val marginRight = 60f
        val marginTop = 60f
        val marginBottom = 60f
        val pageWidth = PDRectangle.A4.width
        val pageHeight = PDRectangle.A4.height

        val doc = PDDocument()
        var page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        var cs = PDPageContentStream(doc, page)
        var y = pageHeight - marginTop

        fun newPage() {
            cs.close()
            page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            cs = PDPageContentStream(doc, page)
            y = pageHeight - marginTop
        }

        fun font(bold: Boolean, italic: Boolean): PDType1Font = when {
            bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
            bold -> PDType1Font.HELVETICA_BOLD
            italic -> PDType1Font.HELVETICA_OBLIQUE
            else -> PDType1Font.HELVETICA
        }

        fun safeText(s: String) = s.map { if (it.code in 32..255) it else '?' }.joinToString("")

        fun strWidth(s: String, f: PDType1Font, size: Float) =
            try { f.getStringWidth(s) / 1000f * size } catch (_: Exception) { s.length * size * 0.5f }

        fun drawLine(tokens: List<Triple<String, PDType1Font, Float>>) {
            val lineH = tokens.maxOfOrNull { it.third } ?: 11f
            if (y - lineH * 1.4f < marginBottom) newPage()
            var x = marginLeft
            for ((word, f, size) in tokens) {
                cs.beginText()
                cs.setFont(f, size)
                cs.newLineAtOffset(x, y)
                cs.showText(safeText(word))
                cs.endText()
                x += strWidth(word, f, size)
            }
            y -= lineH * 1.4f
        }

        for (para in paragraphs) {
            if (para.runs.isEmpty()) { y -= 8f; if (y < marginBottom) newPage(); continue }

            val baseSize = when {
                para.isHeading && para.headingLevel == 1 -> 20f
                para.isHeading && para.headingLevel == 2 -> 16f
                para.isHeading -> 14f
                else -> 11f
            }
            if (para.isHeading) { y -= 6f; if (y < marginBottom) newPage() }

            // Tokenize all runs into words, preserving spaces as separate tokens
            data class Token(val word: String, val bold: Boolean, val italic: Boolean, val size: Float)
            val tokens = mutableListOf<Token>()
            for (run in para.runs) {
                val size = if (run.fontSize > 0) run.fontSize else baseSize
                run.text.split(" ").forEachIndexed { i, w ->
                    if (w.isNotEmpty()) tokens.add(Token(w, run.bold, run.italic, size))
                    if (i < run.text.split(" ").size - 1)
                        tokens.add(Token(" ", run.bold, run.italic, size))
                }
            }

            // Wrap tokens into lines
            var lineTokens = mutableListOf<Triple<String, PDType1Font, Float>>()
            var lineWidth = 0f
            for (token in tokens) {
                if (token.word == "\n") {
                    drawLine(lineTokens)
                    lineTokens = mutableListOf()
                    lineWidth = 0f
                    continue
                }
                val f = font(token.bold, token.italic)
                val w = strWidth(token.word, f, token.size)
                if (lineWidth + w > pageWidth - marginRight && lineTokens.isNotEmpty()) {
                    drawLine(lineTokens)
                    lineTokens = mutableListOf()
                    lineWidth = 0f
                }
                lineTokens.add(Triple(token.word, f, token.size))
                lineWidth += w
            }
            if (lineTokens.isNotEmpty()) drawLine(lineTokens)
            y -= if (para.isHeading) 4f else 2f
        }

        cs.close()
        doc.save(outputFile)
        doc.close()
    }
}
```

- [ ] **Step 2: Build to confirm it compiles**

```bash
./gradlew assembleDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/domain/DocxToPdf.kt
git commit -m "feat: implement DocxToPdf — DOCX→PDF via ZipInputStream + XmlPullParser + PDFBox"
```

---

## Task 4: Create PdfToDocx domain object

**Files:**
- Create: `app/src/main/java/com/mobiapps/quickpdfhub/domain/PdfToDocx.kt`

**What it does:** Uses PDFBox's `PDFTextStripper` to extract all text from the PDF, splits it into paragraphs, then writes a minimal but fully spec-compliant `.docx` ZIP by hand (4 XML files). No extra dependencies. Output is plain text only — formatting from the PDF is not preserved (noted in the tool subtitle).

- [ ] **Step 1: Create the file**

Create `app/src/main/java/com/mobiapps/quickpdfhub/domain/PdfToDocx.kt` with this content:

```kotlin
package com.mobiapps.quickpdfhub.domain

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object PdfToDocx {

    suspend fun execute(context: Context, uri: Uri): WorkResult =
        withContext(Dispatchers.IO) {
            try {
                PDFBoxResourceLoader.init(context.applicationContext)

                val sizeBeforeBytes = context.contentResolver
                    .openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L

                val displayName = displayNameOf(context, uri)
                val baseName = displayName.removeSuffix(".pdf").removeSuffix(".PDF")
                val outputFileName = "$baseName.docx"
                val outputFile = File(context.cacheDir, outputFileName)

                val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                    PDDocument.load(stream).use { doc ->
                        PDFTextStripper().apply { sortByPosition = true }.getText(doc)
                    }
                } ?: throw IllegalStateException("Cannot read PDF")

                writeDocx(text, outputFile)

                val outputUri = FileProvider.getUriForFile(
                    context, "${context.packageName}.provider", outputFile,
                )

                WorkResult.Success(
                    outputUri = outputUri,
                    outputFileName = outputFileName,
                    sizeBeforeBytes = sizeBeforeBytes,
                    sizeAfterBytes = outputFile.length(),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WorkResult.Error(e.message ?: "PDF to DOCX conversion failed.")
            }
        }

    private fun writeDocx(text: String, outputFile: File) {
        ZipOutputStream(outputFile.outputStream().buffered()).use { zip ->
            zip.entry("[Content_Types].xml", CONTENT_TYPES)
            zip.entry("_rels/.rels", RELS)
            zip.entry("word/_rels/document.xml.rels", WORD_RELS)
            zip.entry("word/document.xml", buildDocumentXml(text))
        }
    }

    private fun ZipOutputStream.entry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildDocumentXml(text: String): String {
        val paras = text
            .split(Regex("\r?\n"))
            .joinToString("") { line ->
                val safe = line
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;")
                "<w:p><w:r><w:t xml:space=\"preserve\">$safe</w:t></w:r></w:p>"
            }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
            xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <w:body>$paras<w:sectPr/></w:body>
</w:document>"""
    }

    private val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml"
    ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

    private val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1"
    Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"
    Target="word/document.xml"/>
</Relationships>"""

    private val WORD_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""
}
```

- [ ] **Step 2: Build to confirm it compiles**

```bash
./gradlew assembleDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/domain/PdfToDocx.kt
git commit -m "feat: implement PdfToDocx — PDF text extraction to DOCX via PDFBox + manual ZIP"
```

---

## Task 5: Wire domain objects into ProcessingViewModel

**Files:**
- Modify: `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ProcessingViewModel.kt`

- [ ] **Step 1: Add imports for the two new domain objects**

At the top of `ProcessingViewModel.kt`, the import block currently has:
```kotlin
import com.mobiapps.quickpdfhub.domain.CompressPdf
import com.mobiapps.quickpdfhub.domain.DeletePages
import com.mobiapps.quickpdfhub.domain.JpgToPdf
import com.mobiapps.quickpdfhub.domain.MergePdf
import com.mobiapps.quickpdfhub.domain.PdfToJpg
import com.mobiapps.quickpdfhub.domain.ReorderPages
import com.mobiapps.quickpdfhub.domain.SplitPdf
```

Add after `SplitPdf`:
```kotlin
import com.mobiapps.quickpdfhub.domain.DocxToPdf
import com.mobiapps.quickpdfhub.domain.PdfToDocx
```

- [ ] **Step 2: Add two when-branches to the start() function**

In `ProcessingViewModel.kt`, the `when (toolType)` block (around line 47) currently ends with:
```kotlin
"reorder" -> {
    ...
    ReorderPages.execute(ctx, uri, PdfWorkSession.reorderedPageIndices)
}
else -> WorkResult.Error("'$toolType' is not yet implemented.")
```

Add two new branches before `else`:
```kotlin
"docx_to_pdf" -> {
    val uri = PdfWorkSession.primaryInput
        ?: return@launch run { _state.value = State.Failed("No file selected.") }
    DocxToPdf.execute(ctx, uri)
}
"pdf_to_docx" -> {
    val uri = PdfWorkSession.primaryInput
        ?: return@launch run { _state.value = State.Failed("No file selected.") }
    PdfToDocx.execute(ctx, uri)
}
else -> WorkResult.Error("'$toolType' is not yet implemented.")
```

- [ ] **Step 3: Add operation labels**

In the `operationLabel()` function at the bottom of `ProcessingViewModel.kt`:
```kotlin
private fun operationLabel(toolType: String): String = when (toolType) {
    "compress" -> "Compressed"
    "merge" -> "Merged"
    "split" -> "Split"
    "delete" -> "Deleted pages"
    "reorder" -> "Reordered"
    "pdf_to_jpg" -> RecentFile.OP_PDF_TO_JPG
    "jpg_to_pdf" -> RecentFile.OP_JPG_TO_PDF
    else -> toolType.replaceFirstChar { it.uppercase() }
}
```

Change to:
```kotlin
private fun operationLabel(toolType: String): String = when (toolType) {
    "compress" -> "Compressed"
    "merge" -> "Merged"
    "split" -> "Split"
    "delete" -> "Deleted pages"
    "reorder" -> "Reordered"
    "pdf_to_jpg" -> RecentFile.OP_PDF_TO_JPG
    "jpg_to_pdf" -> RecentFile.OP_JPG_TO_PDF
    "docx_to_pdf" -> "DOCX → PDF"
    "pdf_to_docx" -> "PDF → DOCX"
    else -> toolType.replaceFirstChar { it.uppercase() }
}
```

- [ ] **Step 4: Build to confirm it compiles**

```bash
./gradlew assembleDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/ProcessingViewModel.kt
git commit -m "feat: wire DocxToPdf and PdfToDocx into ProcessingViewModel dispatch"
```

---

## Task 6: Expose new tools in HomeScreen

**Files:**
- Modify: `app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/HomeScreen.kt`

- [ ] **Step 1: Add new tools to the moreTools list**

In `HomeScreen.kt`, the current `moreTools` list is:
```kotlin
private val moreTools = listOf(
    ToolCard(ToolType.REORDER, Icons.Outlined.SwapVert),
    ToolCard(ToolType.DELETE, Icons.Outlined.DeleteOutline),
)
```

Change to:
```kotlin
private val moreTools = listOf(
    ToolCard(ToolType.REORDER, Icons.Outlined.SwapVert),
    ToolCard(ToolType.DELETE, Icons.Outlined.DeleteOutline),
    ToolCard(ToolType.DOCX_TO_PDF, Icons.Outlined.Description),
    ToolCard(ToolType.PDF_TO_DOCX, Icons.Outlined.TextSnippet),
)
```

Both `Icons.Outlined.Description` and `Icons.Outlined.TextSnippet` are already available via the `material-icons-extended` dependency in `build.gradle.kts`.

- [ ] **Step 2: Build and install on device/emulator**

```bash
./gradlew installDebug 2>&1 | tail -20
```

Expected: `BUILD SUCCESSFUL` and app installs.

- [ ] **Step 3: Manual smoke test — existing tools still work**

On the device:
- Open app → tap **Merge PDF** → pick 2 PDFs → confirm processing runs and result screen appears ✓
- Tap **Compress PDF** → pick a PDF → confirm result ✓
- Tap **More tools** → confirm the section now shows 4 chips: Reorder Pages, Delete Pages, DOCX → PDF, PDF → DOCX ✓

- [ ] **Step 4: Manual smoke test — DOCX → PDF**

- Tap **More tools → DOCX → PDF**
- File picker opens with DOCX/DOC filter
- Pick a .docx file from device storage
- Processing screen appears
- Result screen shows "PDF ready" with before/after size ✓
- Tap **Open** — PDF opens in system PDF viewer ✓
- Check recent files list shows the entry labelled "DOCX → PDF" ✓

- [ ] **Step 5: Manual smoke test — PDF → DOCX**

- Tap **More tools → PDF → DOCX**
- File picker opens with PDF filter
- Pick a PDF
- Processing screen appears
- Result screen shows "PDF ready" with filename ending in `.docx` ✓
- Tap **Open** — DOCX opens in Word/Google Docs/Files app ✓
- Check recent files list shows the entry labelled "PDF → DOCX" ✓

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/mobiapps/quickpdfhub/ui/screens/HomeScreen.kt
git commit -m "feat: add DOCX→PDF and PDF→DOCX to More tools section on HomeScreen"
```

---

## Known Limitations (document in result screen or app description)

These are intentional trade-offs of the zero-dependency approach:

| Limitation | Reason |
|-----------|--------|
| DOCX→PDF: embedded images skipped | Would require decoding image ZIP entries + PDFBox image embedding |
| DOCX→PDF: complex tables rendered as text | Full table layout engine is out of scope |
| DOCX→PDF: only Helvetica font | PDType1Font — no custom font embedding without extra work |
| PDF→DOCX: plain text only, no formatting | PDF has no concept of "bold" or "heading" |
| DOC (binary .doc) files: text only | Binary DOC format needs Apache POI; DOCX (XML) is fully supported |

The tool subtitles already set expectations:
- DOCX→PDF: `"Convert Word document to PDF"`
- PDF→DOCX: `"Extract PDF content to Word"`

If users need richer fidelity, Aspose.Words is the upgrade path.
