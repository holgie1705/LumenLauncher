package com.lumen.tv

import android.app.Application
import android.content.Context
import org.json.JSONObject

class LumenApp : Application(), coil.ImageLoaderFactory {
    /** Globaler Bild-Lader mit kleinem Cache (8 % statt 25 % des App-Speichers) und 16-Bit-Bitmaps -> deutlich weniger RAM. */
    override fun newImageLoader() = coil.ImageLoader.Builder(this)
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.08).build() }
        .allowRgb565(true)
        .components { add(coil.decode.SvgDecoder.Factory()) }
        .crossfade(false)
        .build()

    override fun onCreate() {
        super.onCreate()
        // Sprache früh setzen, damit auch Service/Toasts die richtige Sprache nutzen.
        Lang.init(this)
        Lang.apply(loadPrefs(this).lang)
        GoalWatch.start(this)
        A11yGuard.ensure(this)
    }

    /** Wenn Android Speicher braucht: Bild-Cache freigeben (lädt bei Bedarf neu – keine schlechtere Qualität). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Ab „moderat“ (App im Hintergrund) oder laufender Speichernot den Bild-Cache leeren.
        if (level >= TRIM_MEMORY_RUNNING_LOW || level >= TRIM_MEMORY_BACKGROUND) {
            runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
        }
    }
}

/**
 * Selbstreparatur der Bedienungshilfe „Lumen Home-Taste“: Android nimmt sie bei „Stoppen erzwingen“
 * (und auf manchen Boxen bei Updates) aus der Liste der aktiven Dienste. Hat Lumen per ADB die Berechtigung
 * WRITE_SECURE_SETTINGS bekommen (pm grant com.lumen.tv android.permission.WRITE_SECURE_SETTINGS),
 * trägt es sich beim Start selbst wieder ein – andere aktive Bedienungshilfen bleiben dabei erhalten.
 */
object A11yGuard {
    private const val COMP = "com.lumen.tv/com.lumen.tv.OverrideService"
    fun canRepair(ctx: Context) =
        ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED
    fun ensure(ctx: Context): Boolean = canRepair(ctx) && runCatching {
        val cr = ctx.contentResolver
        val key = android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        val list = android.provider.Settings.Secure.getString(cr, key).orEmpty().split(':').filter { it.isNotBlank() }
        val ours = list.any { it.equals(COMP, true) || it.equals("com.lumen.tv/.OverrideService", true) }
        if (!ours) android.provider.Settings.Secure.putString(cr, key, (list + COMP).joinToString(":"))
        android.provider.Settings.Secure.putInt(cr, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        true
    }.getOrDefault(false)
}

/** Liest die gespeicherten Einstellungen ohne ViewModel (für Services und Receiver). */
fun loadPrefs(ctx: Context): Prefs = runCatching {
    val sp = ctx.getSharedPreferences("lumen", Context.MODE_PRIVATE)
    prefsFromJson(JSONObject(sp.getString("prefs", "{}") ?: "{}"))
}.getOrDefault(Prefs())
