package com.example.exifcompose

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

private val DATE_FORMAT = DateTimeFormatter
    .ofPattern("uuuu:MM:dd HH:mm:ss", Locale.US)
    .withResolverStyle(ResolverStyle.STRICT)

fun formatCoordinate(value: Double) = String.format(Locale.US, "%.6f", value)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application

    var uri by mutableStateOf<Uri?>(null)
        private set
    var bitmap by mutableStateOf<android.graphics.Bitmap?>(null)
        private set
    var values by mutableStateOf<ExifValues?>(null)
        private set
    var canEdit by mutableStateOf(false)
        private set
    var isEditing by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    var dateText by mutableStateOf("")
    var latText by mutableStateOf("")
    var lonText by mutableStateOf("")
    var makeText by mutableStateOf("")
    var modelText by mutableStateOf("")

    var dateError by mutableStateOf<Int?>(null)
    var latError by mutableStateOf<Int?>(null)
    var lonError by mutableStateOf<Int?>(null)

    var message by mutableStateOf<String?>(null)
        private set

    /** Запрос к системе на разрешение записи. Обрабатывается в ExifApp. */
    var writeRequest by mutableStateOf<IntentSender?>(null)
        private set

    fun onImagePicked(newUri: Uri) {
        uri = newUri
        values = null
        bitmap = null
        canEdit = false
        isEditing = false
        loadImage()
    }

    fun startEdit() {
        val current = values ?: return
        if (!canEdit) return

        dateText = current.date.orEmpty()
        latText = current.latitude?.let(::formatCoordinate).orEmpty()
        lonText = current.longitude?.let(::formatCoordinate).orEmpty()
        makeText = current.make.orEmpty()
        modelText = current.model.orEmpty()

        dateError = null
        latError = null
        lonError = null
        isEditing = true
    }

    fun cancelEdit() {
        isEditing = false
    }

    fun save() {
        val currentUri = uri ?: return
        val old = values ?: return
        if (isSaving) return

        val new = checkForm(old) ?: return

        if (new == old) {
            isEditing = false
            return
        }

        viewModelScope.launch {
            isSaving = true
            try {
                withContext(Dispatchers.IO) {
                    ExifRepository.writeValues(context, currentUri, old, new)
                }
                isEditing = false
                showMessage(R.string.saved)
                loadImage()
            } catch (e: SecurityException) {
                // Нет прав на запись — просим у системы
                val sender = requestWriteAccess(e, currentUri)
                if (sender != null) {
                    writeRequest = sender
                } else {
                    showMessage(R.string.err_save, e.message.orEmpty())
                }
            } catch (e: Exception) {
                showMessage(R.string.err_save, e.message.orEmpty())
            } finally {
                isSaving = false
            }
        }
    }

    fun messageShown() {
        message = null
    }

    fun writeRequestHandled() {
        writeRequest = null
    }

    fun showMessage(id: Int, vararg args: Any) {
        message = context.getString(id, *args)
    }


    private fun requestWriteAccess(e: SecurityException, fileUri: Uri): IntentSender? = try {
        when {
            Build.VERSION.SDK_INT >= 30 ->
                MediaStore.createWriteRequest(
                    context.contentResolver,
                    listOf(fileUri)
                ).intentSender

            Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException ->
                e.userAction.actionIntent.intentSender

            else -> null
        }
    } catch (ex: Exception) {
        null
    }

    private fun loadImage() {
        val currentUri = uri ?: return

        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    Triple(
                        ExifRepository.readValues(context, currentUri),
                        ExifRepository.loadBitmap(context, currentUri),
                        ExifRepository.isWritable(context, currentUri)
                    )
                }
                if (uri == currentUri) {
                    values = result.first
                    bitmap = result.second
                    canEdit = result.third
                }
            } catch (e: Exception) {
                showMessage(R.string.err_read)
            }
        }
    }

    private fun checkForm(old: ExifValues): ExifValues? {
        val date = dateText.trim()
        val lat = latText.trim().replace(',', '.')
        val lon = lonText.trim().replace(',', '.')

        dateError = null
        latError = null
        lonError = null

        if (!isDateValid(date, old.date)) {
            dateError = R.string.err_date
        }

        var latitude: Double? = null
        var longitude: Double? = null

        if (lat.isNotEmpty() || lon.isNotEmpty()) {
            if (lat.isEmpty() || lon.isEmpty()) {
                latError = R.string.err_gps_pair
                lonError = R.string.err_gps_pair
            } else {
                latitude = parseCoordinate(lat, old.latitude, -90.0, 90.0)
                longitude = parseCoordinate(lon, old.longitude, -180.0, 180.0)
                if (latitude == null) latError = R.string.err_lat
                if (longitude == null) lonError = R.string.err_lon
            }
        }

        if (dateError != null || latError != null || lonError != null) return null

        return ExifValues(
            date = date.ifEmpty { null },
            latitude = latitude,
            longitude = longitude,
            make = makeText.trim().ifEmpty { null },
            model = modelText.trim().ifEmpty { null }
        )
    }

    private fun isDateValid(text: String, oldDate: String?) =
        text.isEmpty() || text == oldDate || try {
            LocalDateTime.parse(text, DATE_FORMAT)
            true
        } catch (_: DateTimeParseException) {
            false
        }

    private fun parseCoordinate(
        text: String,
        old: Double?,
        min: Double,
        max: Double
    ): Double? {
        if (old != null && text == formatCoordinate(old)) return old
        return text.toDoubleOrNull()?.takeIf { it in min..max }
    }
}