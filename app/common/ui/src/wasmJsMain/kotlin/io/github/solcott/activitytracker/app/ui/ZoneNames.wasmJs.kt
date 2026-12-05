@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.solcott.activitytracker.app.ui

// Returns a JS string, as Countries.wasmJs.kt's does. The parameters are used inside js(), which detekt can't see; an id the browser
// doesn't know throws, which reads as null.
@Suppress("UnusedParameter")
private fun intlZoneName(zone: JsString, millis: Double, style: JsString): JsString? =
    js(
        """(() => {
            try {
                const format = new Intl.DateTimeFormat(undefined, { timeZone: zone, timeZoneName: style });
                const parts = format.formatToParts(new Date(millis));
                return parts.find((p) => p.type === 'timeZoneName')?.value ?? null;
            } catch (e) {
                return null;
            }
        })()""",
    )

actual fun zoneName(zoneId: String, epochSeconds: Long, long: Boolean): String =
    intlZoneName(zoneId.toJsString(), epochSeconds * MILLIS_PER_SECOND, (if (long) "long" else "short").toJsString())?.toString() ?: zoneId

private const val MILLIS_PER_SECOND = 1000.0
