package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.docs.CanvasStorageManager
import com.example.data.model.CanvasNotebook
import com.example.data.model.CanvasPage
import com.example.data.model.PaperTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CanvasViewModel(
    private val storage: CanvasStorageManager
) : ViewModel() {

    private val _notebooks = MutableStateFlow<List<CanvasNotebook>>(emptyList())
    val notebooks: StateFlow<List<CanvasNotebook>> = _notebooks.asStateFlow()

    private val _activeNotebook = MutableStateFlow<CanvasNotebook?>(null)
    val activeNotebook: StateFlow<CanvasNotebook?> = _activeNotebook.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        refreshNotebooks()
    }

    fun refreshNotebooks() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { storage.listNotebooks() }
            _notebooks.value = loaded
        }
    }

    fun createBlankNotebook(
        title: String,
        coverColorKey: String,
        template: PaperTemplate,
        folderName: String = ""
    ) {
        viewModelScope.launch {
            val nb = withContext(Dispatchers.IO) {
                storage.createBlankNotebook(title, coverColorKey, template, folderName)
            }
            _notebooks.value = listOf(nb) + _notebooks.value
            _activeNotebook.value = nb
        }
    }

    fun importPdfNotebook(uri: Uri) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = withContext(Dispatchers.IO) {
                    storage.copyPdfFromUri(uri)
                }
                res.onSuccess { (title, fileName, pageCount) ->
                    val nb = withContext(Dispatchers.IO) {
                        storage.createFromPdf(title, fileName, pageCount)
                    }
                    _notebooks.value = listOf(nb) + _notebooks.value
                    _activeNotebook.value = nb
                    _events.tryEmit("تم فتح $title للكتابة والتعليق")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "تعذر استيراد ملف PDF")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openRawPdfInCanvas(rawFile: File, title: String) {
        if (!rawFile.exists()) {
            _events.tryEmit("الملف الأصلي غير متاح على الجهاز")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = withContext(Dispatchers.IO) {
                    storage.copyExistingRawPdf(rawFile, title)
                }
                res.onSuccess { (cleanTitle, fileName, pageCount) ->
                    val nb = withContext(Dispatchers.IO) {
                        storage.createFromPdf(cleanTitle, fileName, pageCount)
                    }
                    _notebooks.value = listOf(nb) + _notebooks.value
                    _activeNotebook.value = nb
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "تعذر فتح ملف PDF في لوحة الرسم")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openNotebook(notebook: CanvasNotebook) {
        _activeNotebook.value = notebook
    }

    fun closeNotebook() {
        _activeNotebook.value = null
        refreshNotebooks()
    }

    fun saveNotebook(notebook: CanvasNotebook) {
        _activeNotebook.value = notebook
        viewModelScope.launch(Dispatchers.IO) {
            storage.saveNotebook(notebook)
            val list = storage.listNotebooks()
            _notebooks.value = list
        }
    }

    fun renameNotebook(notebook: CanvasNotebook, newTitle: String, newFolder: String) {
        val updated = notebook.copy(
            title = newTitle.trim().ifBlank { notebook.title }.take(120),
            folderName = newFolder.trim().take(60),
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            storage.saveNotebook(updated)
            _notebooks.value = storage.listNotebooks()
            if (_activeNotebook.value?.id == updated.id) {
                _activeNotebook.value = updated
            }
        }
    }

    fun deleteNotebook(notebook: CanvasNotebook) {
        viewModelScope.launch(Dispatchers.IO) {
            storage.deleteNotebook(notebook)
            _notebooks.value = storage.listNotebooks()
            if (_activeNotebook.value?.id == notebook.id) {
                _activeNotebook.value = null
            }
            _events.tryEmit("تم حذف الدفتر")
        }
    }

    suspend fun copyPhotoFromUri(uri: Uri): Result<Pair<String, Float>> =
        withContext(Dispatchers.IO) { storage.copyPhotoFromUri(uri) }

    suspend fun loadImageBitmap(fileName: String): Bitmap? =
        withContext(Dispatchers.IO) { storage.loadImageBitmap(fileName) }

    suspend fun renderPdfPage(pdfFileName: String, pageIndex: Int): Bitmap? =
        withContext(Dispatchers.IO) { storage.renderPdfPage(pdfFileName, pageIndex, maxWidth = 1440) }

    fun exportPagePng(uri: Uri, notebook: CanvasNotebook, page: CanvasPage) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { storage.exportPagePng(uri, notebook, page) }
            res.onSuccess { _events.tryEmit("تم تصدير الصفحة كصورة PNG") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تصدير الصورة") }
        }
    }

    fun exportNotebookPdf(uri: Uri, notebook: CanvasNotebook) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { storage.exportNotebookPdf(uri, notebook) }
            res.onSuccess { _events.tryEmit("تم تصدير الدفتر كملف PDF") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تصدير ملف PDF") }
        }
    }
}
