package com.makay.browser.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.makay.browser.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class PdfViewerActivity : ComponentActivity() {

    private lateinit var pdfRenderer: PdfRenderer
    private var pageCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val filePath = intent.getStringExtra("pdf_path") ?: { finish() }()
        val file = File(filePath)
        if (!file.exists()) { finish() }()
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
                    val height = (page.height.toFloat() * width / page.width).toInt()
                    val bitmap = Bitmap.createBitmap(width, coerceAtLeast(height, 1), Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmap
                }
            )
        }
    }

    private fun coerceAtLeast(value: Int, min: Int): Int = if (value < min) min else value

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

@Composable
private fun PdfViewerContent(
    pageCount: Int,
    onClose: () -> Unit,
    renderPage: (Int) -> Bitmap
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(0) }
    var currentBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun loadPage(index: Int) {
        if (index < 0 || index >= pageCount || isRendering) return
        isRendering = true
        currentBitmap = null
        scope.launch(Dispatchers.Default) {
            val bitmap = renderPage(index)
            withContext(Dispatchers.Main) {
                currentBitmap = bitmap.androidImageBitmap()
                currentPage = index
                isRendering = false
            }
        }
    }

    loadPage(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF Görüntüleyici") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = androidx.compose.material.icons.filled.Close,
                            contentDescription = "Kapat"
                        )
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
            if (currentBitmap != null) {
                androidx.compose.ui.Image(
                    imageBitmap = currentBitmap,
                    contentDescription = "PDF sayfa ${currentPage + 1}",
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (isRendering) {
                Text("Yükleniyor...")
            }
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { loadPage(currentPage - 1) },
                    enabled = currentPage > 0 && !isRendering
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.filled.ArrowBack,
                        contentDescription = "Önceki"
                    )
                }
                Text("${currentPage + 1} / $pageCount")
                IconButton(
                    onClick = { loadPage(currentPage + 1) },
                    enabled = currentPage < pageCount - 1 && !isRendering
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.filled.ArrowForward,
                        contentDescription = "Sonraki"
                    )
                }
            }
        }
    }
}
