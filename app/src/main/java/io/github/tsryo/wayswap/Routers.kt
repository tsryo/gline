package io.github.tsryo.wayswap

import org.json.JSONException
import org.json.JSONObject

/** Turns located stops into a road-following line. Blocking; call from Dispatchers.IO. */
interface Router {
    fun route(stops: List<Stop>, mode: TravelMode): RoutedPath
}

/**
 * OSRM on the OpenStreetMap community server (FOSSGIS), which runs separate car, bike and foot
 * profiles. Free and keyless; the line goes through the same stops as the Google route, but
 * between them it takes OSRM's choice of road.
 */
object OsrmRouter : Router {
    override fun route(stops: List<Stop>, mode: TravelMode): RoutedPath {
        val profile = when (mode) {
            TravelMode.DRIVE -> "routed-car"
            TravelMode.BICYCLE -> "routed-bike"
            TravelMode.WALK -> "routed-foot"
        }
        val coords = stops.joinToString(";") { "%.6f,%.6f".format(java.util.Locale.ROOT, it.position.lng, it.position.lat) }
        val url = "https://routing.openstreetmap.de/$profile/route/v1/driving/$coords" +
            "?overview=full&geometries=polyline6&steps=false"

        val json = try {
            JSONObject(Http.get(url))
        } catch (e: HttpException) {
            throw ConversionException("OpenStreetMap routing failed: ${messageFrom(e.body) ?: "HTTP ${e.code}"}")
        }
        if (json.optString("code") != "Ok") {
            throw ConversionException("OpenStreetMap routing failed: ${json.optString("message", json.optString("code"))}")
        }
        val route = json.getJSONArray("routes").getJSONObject(0)
        return RoutedPath(
            points = Polyline.decode(route.getString("geometry"), precision = 6),
            distanceMeters = route.getDouble("distance"),
            durationSeconds = route.getDouble("duration"),
            engine = "OpenStreetMap",
        )
    }

    private fun messageFrom(body: String): String? =
        try {
            JSONObject(body).optString("message").takeIf { it.isNotBlank() }
        } catch (_: JSONException) {
            null
        }
}
