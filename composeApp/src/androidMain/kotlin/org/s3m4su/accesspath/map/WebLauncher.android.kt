package org.s3m4su.accesspath.map

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri

actual fun openWebUrl(url: String) {
    val context = mapsContext ?: return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Sin navegador disponible: no se hace nada.
    }
}
