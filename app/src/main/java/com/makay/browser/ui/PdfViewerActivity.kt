package com.makay.browser.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PdfViewerActivity : ComponentActivity() {

    private lateinit var pdfRenderer: PdfRenderer
    private var pageCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val filePath = intent.getStringExtra("pdf_path") ?: return
        val file = File(filePath)
        if (!file.exists()) {
            finish()
            return
        }
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        pdfRenderer = PdfRenderer(fd)
        pageCount = pdfRenderer.pageCount
        setContent {
            PdfViewerContent(
                pageCount = pageCount,
                onClose = { finish() },
                renderPage = { index ->
                    val page = pdfRenderer.openPage(index)
                    val width = 1200
                    val height = (page.height.toFloat() * width / page.width).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmap
                }
            )
        }
    }

    private fun Int.coerceAtLeast(min: Int): Int = if (this < min) min else this

    override fun onDestroy() {
        pdfRenderer.close()
        super.onDestroy()
    }

    companion object {
        fun intent(context: Activity, pdfPath: String): Intent =
            Intent(context, PdfViewerActivity::class.java).apply {
                putExtra("pdf_path", pdfPath)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfViewerContent(
    pageCount: Int,
    onClose: () -> Unit,
    renderPage: (Int) -> Bitmap
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(0) }
    var isRendering by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun loadPage(index: Int) {
        if (index < 0 || index >= pageCount || isRendering) return
        isRendering = true
        scope.launch(Dispatchers.Default) {
            renderPage(index)
            withContext(Dispatchers.Main) {
                currentPage = index
                isRendering = false
            }
        }
    }

    loadPage(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF G\u00f6r\u00fcnt\u00fcleyici") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        androidx.compose.material3.Text("\u00d7")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Sayfa ${currentPage + 1} / $pageCount",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp)
            )
            if (isRendering) {
                Text(text = "Y\u00fckleniyor...")
            }
        }
    }
}
