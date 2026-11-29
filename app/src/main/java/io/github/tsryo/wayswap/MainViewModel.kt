package io.github.tsryo.wayswap

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("wayswap", Context.MODE_PRIVATE)

    var input by mutableStateOf("")
    var progress by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var result by mutableStateOf<Conversion?>(null)
        private set

    /** True while the result came from a route file rather than a Maps link. */
    var fromFile by mutableStateOf(false)
        private set

    /** Null means "use the mode in the link". */
    var modeChoice by mutableStateOf(prefs.getString(KEY_MODE, null)?.let { runCatching { TravelMode.valueOf(it) }.getOrNull() })
        private set

    /** The package of the app last picked in "Open in…", if any. */
    var openWith by mutableStateOf(prefs.getString(KEY_OPEN_WITH, null))
        private set

    /** Set while the converter waits for the UI to ask for location access. */
    var locationRequest by mutableStateOf<CompletableDeferred<Boolean>?>(null)
        private set

    private val converter = Converter(Locator(app)) {
        CompletableDeferred<Boolean>().also { locationRequest = it }.await()
    }
    private var job: Job? = null

    fun onShared(text: String) {
        input = text
        convert()
    }

    fun convert() = launchConversion(fromFile = false) {
        converter.convert(input, modeChoice) { progress = it }
    }

    /** A route file opened or shared from another app, or picked with "Open a route file". */
    fun onFile(uri: Uri) = launchConversion(fromFile = true) {
        progress = "Reading the file…"
        val (bytes, name) = withContext(Dispatchers.IO) { GpxFiles.readIncoming(getApplication(), uri) }
        withContext(Dispatchers.Default) { FileConverter.convert(bytes, name) }
    }

    private fun launchConversion(fromFile: Boolean, work: suspend () -> Conversion) {
        job?.cancel()
        result = null
        error = null
        this.fromFile = fromFile
        job = viewModelScope.launch {
            try {
                result = work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ConversionException) {
                error = e.message
            } catch (e: Exception) {
                error = "Something went wrong: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                progress = null
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        locationRequest?.complete(granted)
        locationRequest = null
    }

    fun chooseMode(mode: TravelMode?) {
        modeChoice = mode
        prefs.edit { putString(KEY_MODE, mode?.name) }
        // Changing the mode after converting a link re-runs it with the new mode.
        if (!fromFile && input.isNotBlank() && (result != null || error != null)) convert()
    }

    fun rememberOpenWith(packageName: String) {
        openWith = packageName
        prefs.edit { putString(KEY_OPEN_WITH, packageName) }
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_OPEN_WITH = "open_with"
    }
}
