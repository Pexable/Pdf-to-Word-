package com.example.pdftoword

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        MainActivityHolder.resolver = contentResolver
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF3157C8),
                secondary = Color(0xFF5267A8),
                surface = Color(0xFFF8F9FF)
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    PdfWordScreen()
                }
            }
        }
    }
}

@Composable
private fun PdfWordScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var docxBytes by remember { mutableStateOf<ByteArray?>(null) }
    var savedDocxUri by remember { mutableStateOf<Uri?>(null) }
    var outputName by remember { mutableStateOf("converted-document.docx") }
    var isWorking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Select a PDF file to get started.") }
    var error by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedName = queryDisplayName(uri) ?: "selected.pdf"
            outputName = selectedName.substringBeforeLast('.', selectedName) + ".docx"
            docxBytes = null
            savedDocxUri = null
            error = false
            status = "PDF selected. Tap Convert to DOCX."
        }
    }

    val savePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri ->
        val bytes = docxBytes
        if (uri != null && bytes != null) {
            scope.launch {
                isWorking = true
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                            ?: error("Could not open the destination for writing.")
                    }
                    savedDocxUri = uri
                    status = "DOCX saved successfully."
                    error = false
                } catch (e: Exception) {
                    status = "Save failed: ${e.localizedMessage ?: "Unknown error"}"
                    error = true
                } finally {
                    isWorking = false
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("PDF to Word", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Convert PDF documents into editable Microsoft Word (.docx) files.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.Description, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Selected PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(if (selectedUri == null) "No PDF selected" else selectedName,
                    style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isWorking
                ) {
                    androidx.compose.material3.Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select PDF")
                }
            }
        }

        Button(
            onClick = {
                val uri = selectedUri ?: return@Button
                scope.launch {
                    isWorking = true
                    error = false
                    status = "Extracting PDF text and creating DOCX..."
                    docxBytes = null
                    savedDocxUri = null
                    try {
                        val result = withContext(Dispatchers.IO) {
                            PdfDocxConverter.convert(context, uri)
                        }
                        docxBytes = result
                        status = "Conversion complete. Save your Word document."
                    } catch (e: Exception) {
                        status = when {
                            e.message?.contains("ENCRYPT", true) == true ->
                                "This PDF is encrypted or password-protected."
                            e.message?.contains("NO_TEXT", true) == true ->
                                "No selectable text found. This may be a scanned PDF; OCR is not included."
                            else -> "Conversion failed: ${e.localizedMessage ?: "Unknown error"}"
                        }
                        error = true
                    } finally {
                        isWorking = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = selectedUri != null && !isWorking
        ) {
            Text("Convert to DOCX")
        }

        if (isWorking) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Please wait...")
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Status", fontWeight = FontWeight.SemiBold)
                Text(status, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                if (docxBytes != null) {
                    Text("Output: $outputName", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { savePicker.launch(outputName) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isWorking
                    ) { Text("Save As…") }
                }
                if (savedDocxUri != null) {
                    OutlinedButton(
                        onClick = { openDocx(savedDocxUri!!, context) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open DOCX") }
                    OutlinedButton(
                        onClick = { shareDocx(savedDocxUri!!, context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share DOCX")
                    }
                }
            }
        }

        Text(
            "Note: Text-based PDFs are supported. Scanned PDFs need OCR. Complex page layouts, embedded images, tables, columns and exact fonts may not be preserved.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
        MainActivityHolder.resolver?.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}

// Set by the activity before Compose is shown; avoids retaining an Activity in a global reference.
private object MainActivityHolder {
    var resolver: android.content.ContentResolver? = null
}

private fun openDocx(uri: Uri, context: android.content.Context) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        shareDocx(uri, context)
    }
}

private fun shareDocx(uri: Uri, context: android.content.Context) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share Word document"))
}

private object PdfDocxConverter {
    fun convert(context: android.content.Context, uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open the selected PDF.")
        val pageTexts = input.use { stream ->
            val document = com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream)
            document.use { pdf ->
                if (pdf.isEncrypted) throw IllegalArgumentException("ENCRYPTED")
                val stripper = com.tom_roush.pdfbox.text.PDFTextStripper()
                (1..pdf.numberOfPages).map { page ->
                    stripper.startPage = page
                    stripper.endPage = page
                    stripper.getText(pdf).trim()
                }
            }
        }
        if (pageTexts.all { it.isBlank() }) throw IllegalArgumentException("NO_TEXT")
        return DocxWriter.create(pageTexts)
    }
}

private object DocxWriter {
    fun create(pages: List<String>): ByteArray {
        val documentXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            pages.forEachIndexed { pageIndex, page ->
                val paragraphs = page.split(Regex("\\n\\s*\\n"))
                    .flatMap { block -> block.lines() }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                paragraphs.forEach { paragraph ->
                    append("<w:p><w:r><w:t xml:space=\"preserve\">")
                    append(xmlEscape(paragraph))
                    append("</w:t></w:r></w:p>")
                }
                if (pageIndex != pages.lastIndex) {
                    append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
            }
            append("""<w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>""")
            append("</w:body></w:document>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val output = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(output).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", contentTypes)
            entry("_rels/.rels", rels)
            entry("word/document.xml", documentXml)
        }
        return output.toByteArray()
    }

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
