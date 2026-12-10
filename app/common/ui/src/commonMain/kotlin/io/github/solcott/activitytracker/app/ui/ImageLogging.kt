package io.github.solcott.activitytracker.app.ui

import co.touchlab.kermit.Logger
import co.touchlab.kermit.coil.KermitCoilLogger
import coil3.ImageLoader
import coil3.util.Logger as CoilLogger

/**
 * Sends this loader's log to Kermit under `Coil:<tag>`: warnings and failed loads only, since Coil logs every request at Info and its
 * interceptors at Verbose, and Kermit's global logger lets everything through.
 */
fun ImageLoader.Builder.logToKermit(tag: String): ImageLoader.Builder =
    logger(KermitCoilLogger(Logger.withTag("Coil:$tag")).apply { minLevel = CoilLogger.Level.Warn })
