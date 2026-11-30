package com.sanmateo.sentinel.util

import com.sanmateo.sentinel.data.PrefsManager

object UrlUtils {
    /** Agrega http:// si falta y quita la / final. */
    fun normalize(raw: String): String {
        val trimmed = raw.trim().ifEmpty { PrefsManager.DEFAULT_SERVER }
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
        return withScheme.trimEnd('/')
    }
}
