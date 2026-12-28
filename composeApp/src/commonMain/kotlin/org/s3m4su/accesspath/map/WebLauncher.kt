package org.s3m4su.accesspath.map

import org.s3m4su.accesspath.data.api.API_BASE_URL

/** Abre una URL absoluta en el navegador del sistema. */
expect fun openWebUrl(url: String)

/** Abre una ruta de la web de AccessPath (mismo dominio que la API). */
fun openWebPath(path: String) = openWebUrl(API_BASE_URL.trimEnd('/') + path)
