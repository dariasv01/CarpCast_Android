package com.david.carpcast.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.david.carpcast.R
import com.david.carpcast.journal.SharedForecast
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun ForecastShareButton(data: SharedForecast, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.share_forecast))
    }
    if (open) ForecastSharePreview(data) { open = false }
}

@Composable
private fun ForecastSharePreview(data: SharedForecast, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val species = com.david.carpcast.journal.speciesName(data.species)
    val scope = rememberCoroutineScope()
    var includeLocation by remember(data) { mutableStateOf(data.locationLink(true) != null) }
    var view by remember { mutableStateOf<View?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var ready by remember(data, includeLocation) { mutableStateOf(false) }
    val link = data.locationLink(includeLocation)
    val title = stringResource(if (data.historical) R.string.share_historical else R.string.share_forecast)
    val lines = buildList {
        add("CarpCast · $title")
        add("${data.date} · $species")
        if (link != null) add(data.location!!.name)
        add(context.getString(R.string.share_score, data.score?.toString() ?: "—"))
        if (data.windows.isNotEmpty()) {
            add(context.getString(R.string.share_windows))
            data.windows.take(3).forEach { add("${it.first} · ${it.second}/100") }
        }
        val temps = data.hours.mapNotNull { it.temperature?.takeIf(Double::isFinite) }
        if (temps.isNotEmpty()) add(context.getString(R.string.share_temperature, temps.min(), temps.max()))
        val rain = data.hours.mapNotNull { it.precipitation?.takeIf(Double::isFinite) }
        if (rain.isNotEmpty()) add(context.getString(R.string.share_rain, rain.sum()))
        val winds = data.hours.mapNotNull { it.windSpeed?.takeIf(Double::isFinite) }
        if (winds.isNotEmpty()) add(context.getString(R.string.share_wind, winds.max()))
        val representative = data.hours.maxByOrNull { it.precipitation ?: 0.0 }
        representative?.let { hour ->
            val label = when (skyFor(hour)) {
                Sky.CLEAR -> R.string.wx_clear
                Sky.PARTLY -> R.string.wx_partly
                Sky.CLOUDY -> R.string.wx_cloudy
                Sky.FOG -> R.string.wx_fog
                Sky.DRIZZLE -> R.string.wx_drizzle
                Sky.RAIN -> R.string.wx_rain
                Sky.SNOW -> R.string.wx_snow
                Sky.STORM -> R.string.wx_storm
                Sky.UNKNOWN -> R.string.wx_unknown
            }
            val icon = when (skyFor(hour)) {
                Sky.CLEAR -> "☀"; Sky.PARTLY -> "⛅"; Sky.RAIN, Sky.DRIZZLE -> "☂"
                Sky.SNOW -> "❄"; Sky.STORM -> "⚡"; else -> "☁"
            }
            add("$icon ${context.getString(label)}")
        }
        add(context.getString(R.string.share_hours, data.hours.size))
        add(context.getString(R.string.share_updated, data.generatedAt.ifBlank { "—" }))
        add(context.getString(if (data.historical) R.string.share_history_note else R.string.share_hint))
        if (link != null) {
            add(String.format(Locale.ROOT, "%.5f, %.5f", data.location!!.latitude, data.location.longitude))
            add("© OpenStreetMap contributors · openstreetmap.org/copyright")
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp).heightIn(max = 680.dp)) {
                Text(stringResource(R.string.share_preview), style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = includeLocation, enabled = !busy && data.locationLink(true) != null,
                        onCheckedChange = { includeLocation = it })
                    Text(stringResource(R.string.share_location))
                }
                if (data.locationLink(true) == null) Text(stringResource(R.string.share_no_location))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    key(data, includeLocation) {
                        AndroidView(modifier = Modifier.fillMaxWidth(), factory = { ctx ->
                            val density = ctx.resources.displayMetrics.density
                            LinearLayout(ctx).apply {
                                orientation = LinearLayout.VERTICAL
                                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> ready = width > 0 && height > 0 }
                                setBackgroundColor(Color.rgb(10, 31, 47))
                                setPadding((16*density).toInt(), (16*density).toInt(), (16*density).toInt(), (16*density).toInt())
                                lines.forEachIndexed { index, line ->
                                    addView(TextView(ctx).apply {
                                        text = line; setTextColor(Color.WHITE); textSize = if (index == 0) 21f else 14f
                                        setPadding(0, (5*density).toInt(), 0, (5*density).toInt())
                                    })
                                }
                                if (link != null) {
                                    org.osmdroid.config.Configuration.getInstance().userAgentValue = ctx.packageName
                                    val map = MapView(ctx).apply {
                                        setTileSource(TileSourceFactory.MAPNIK)
                                        setMultiTouchControls(false)
                                        setBuiltInZoomControls(false)
                                        val point = GeoPoint(data.location!!.latitude, data.location.longitude)
                                        controller.setZoom(13.0); controller.setCenter(point)
                                        overlays.add(Marker(this).apply { position = point; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
                                        setOnTouchListener { _, _ -> true }
                                    }
                                    addView(map, LinearLayout.LayoutParams(-1, (200*density).toInt()))
                                }
                                view = this
                            }
                        }, onRelease = { layout ->
                            for (i in 0 until layout.childCount) (layout.getChildAt(i) as? MapView)?.onDetach()
                            if (view === layout) view = null
                        })
                    }
                }
                if (failed) Text(stringResource(R.string.share_error), color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.field_cancel)) }
                    Button(enabled = !busy && ready && view != null, onClick = {
                        val target = view ?: return@Button
                        busy = true; failed = false
                        scope.launch {
                            var bitmap: Bitmap? = null
                            try {
                                // Drawing the native preview also captures its map tiles and marker.
                                val width = 1080
                                val height = (target.height.toLong() * width / target.width).toInt().coerceAtLeast(1)
                                require(height <= 8000)
                                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bitmap!!)
                                canvas.scale(width.toFloat()/target.width, width.toFloat()/target.width)
                                target.draw(canvas)
                                val file = withContext(Dispatchers.IO) {
                                    val folder = File(context.cacheDir, "shared-forecasts").apply { mkdirs() }
                                    folder.listFiles()?.filter { it.lastModified() < System.currentTimeMillis()-86_400_000 }?.forEach { it.delete() }
                                    File(folder, "forecast-${java.util.UUID.randomUUID()}.png").also { file ->
                                        file.outputStream().use { check(bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                                    }
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
                                val text = lines.joinToString("\n") + (link?.let { "\n$it" } ?: "")
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, text)
                                    clipData = ClipData.newUri(context.contentResolver, "CarpCast", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_forecast)))
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (e: Exception) {
                                android.util.Log.e("ForecastShare", "Unable to prepare forecast card", e)
                                failed = true
                            }
                            finally { bitmap?.recycle(); busy = false }
                        }
                    }) { Text(stringResource(R.string.share_send)) }
                }
            }
        }
    }
}
