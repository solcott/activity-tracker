package io.github.solcott.activitytracker.ios

import io.github.solcott.activitytracker.activityfile.FitDecoder
import io.github.solcott.activitytracker.activityfile.ImportSource
import io.github.solcott.activitytracker.app.HeldPhotoBytes
import io.github.solcott.activitytracker.app.IosAppHost
import io.github.solcott.activitytracker.app.OpenAppLink
import io.github.solcott.activitytracker.app.background.IosBackgroundUploads
import io.github.solcott.activitytracker.app.background.IosDataExports
import io.github.solcott.activitytracker.app.background.IosImportSaves
import io.github.solcott.activitytracker.app.club.CreateClubLimits
import io.github.solcott.activitytracker.app.host.AppHost
import io.github.solcott.activitytracker.app.profile.EditProfileLimits
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ExportedFile
import io.github.solcott.activitytracker.data.export.ExportArchive
import io.github.solcott.activitytracker.data.export.writeToPath
import io.github.solcott.activitytracker.data.importsave.PickedFileSource
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.ImageFormat
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.compressImage
import kotlinx.io.bytestring.ByteString
import platform.Foundation.NSURL

/**
 * Everything `iosApp`'s Swift calls in Kotlin. Swift export turns this into Swift, so a signature here uses only types it can carry: the
 * presenter host's types, [FitDecoder] with its DTOs, a `ByteString`, a data export's archive, and plain values. A type from a module that
 * isn't exported (Compose, Circuit, Metro, `:app-graph` itself) would compile to a stub that stops the app when called
 * (dev/ios-swift-interop).
 *
 * Each function takes the app's `SwiftFitDecoder`, because whichever runs first creates the app's graph: the UI, or a background task when
 * iOS launches the app for one.
 */
object IosApp {
    /**
     * The app's screens, run with no UI (dev/presenter-host): which of sign-in and a signed-in session shows, each tab's stack, and every
     * screen's states. The SwiftUI shell follows it and draws each screen. Started by the first call.
     */
    fun host(fitDecoder: FitDecoder): AppHost = IosAppHost(fitDecoder)

    /**
     * Opens [url], an `activitytracker:` link or a Universal Link the app was opened with (ui/deep-links), now or once a session is open,
     * on the tab its page belongs to. Whether it was one of the app's links. `iOSApp.swift` calls it from `onOpenURL` and
     * `onContinueUserActivity`.
     */
    fun openLink(url: String, fitDecoder: FitDecoder): Boolean = OpenAppLink(fitDecoder, url)

    /**
     * The files the native import screen's document picker gave, by their URLs (`file:` and security scoped), as the sources the import
     * reads a range at a time (feed/batch-import): the same `PickedFileSource` FileKit's picker gives the shared screen, which opens each
     * URL's security scope while it reads and which a batch save keeps as a bookmark. Swift sends them in
     * `ImportActivityEvent.FilesPicked`. A URL that doesn't parse is left out.
     */
    fun importSources(urls: List<String>): List<ImportSource> =
        urls.mapNotNull { NSURL.URLWithString(it) }.map { PickedFileSource(PlatformFile(it)) }

    /**
     * The bytes of the photo a `heldphoto:` URL names (one this device uploaded and the session holds, such as a non-public gear photo),
     * for the native image loader; null for any other URL, when signed out, or when the session doesn't hold it.
     */
    fun heldPhoto(url: String): ByteString? = HeldPhotoBytes(url)

    /**
     * Zips a finished data export into the file at [path], replacing one already there, for the native Account page to offer in the share
     * sheet (auth/data-export). Whether it was written; a failed write leaves no file. Swift awaits it.
     */
    suspend fun writeArchive(archive: ExportArchive, path: String): Boolean = archive.writeToPath(path)

    /**
     * Writes an activity's exported file into the file at [path], replacing one already there, for the native activity page to offer in the
     * share sheet (feed/activity-export). Whether it was written. Swift awaits it.
     */
    suspend fun writeExport(file: ExportedFile, path: String): Boolean = file.writeToPath(path)

    /**
     * A profile photo the native edit profile picked, ready to attach: [image] (any format the platform decodes, a HEIC included) as a JPEG
     * scaled and re-encoded by FileKit at [EditProfileLimits]' size and quality, lower while it is over the byte limit, the call and steps
     * the shared UI's `compressAvatarWithin` makes on Android and desktop, so the photo saved is the same on every platform. Null when
     * [image] can't be read as a picture. Swift awaits it and sends the result in `EditProfileEvent.AvatarPicked`.
     */
    suspend fun compressAvatar(image: ByteString): ByteString? = runSuspendCatching {
        val pixels = EditProfileLimits.avatarPixels
        val source = image.toByteArray()
        suspend fun jpeg(quality: Int) =
            FileKit.compressImage(source, imageFormat = ImageFormat.JPEG, quality = quality, maxWidth = pixels, maxHeight = pixels)
        var photo = jpeg(EditProfileLimits.avatarQuality)
        for (quality in EditProfileLimits.avatarLowerQualities) {
            if (photo.size <= EditProfileLimits.avatarBytes) break
            photo = jpeg(quality)
        }
        ByteString(photo)
    }
        .getOrNull()

    /**
     * A club avatar ([cover] false) or cover photo the native Create club picked, as a JPEG at [CreateClubLimits]' size and quality, the
     * call the shared UI's `compressAvatar` makes on Android and desktop. Null when [image] can't be read as a picture.
     */
    suspend fun compressClubPhoto(image: ByteString, cover: Boolean): ByteString? = runSuspendCatching {
        val pixels = if (cover) CreateClubLimits.coverPixels else CreateClubLimits.avatarPixels
        ByteString(
            FileKit.compressImage(
                image.toByteArray(),
                imageFormat = ImageFormat.JPEG,
                quality = CreateClubLimits.quality,
                maxWidth = pixels,
                maxHeight = pixels,
            ),
        )
    }
        .getOrNull()

    /**
     * Registers the handlers of the app's background tasks: uploading queued writes (data/outbox), finishing batch saves
     * (feed/batch-import) and finishing data exports (auth/data-export). `iOSApp.swift` calls it from its initializer, since iOS takes
     * registrations only until the app finishes launching.
     */
    fun registerBackgroundTasks(fitDecoder: FitDecoder) {
        IosBackgroundUploads.register(fitDecoder)
        IosImportSaves.register(fitDecoder)
        IosDataExports.register(fitDecoder)
    }

    /**
     * Turns on CoreBluetooth state restoration before anything uses Bluetooth (record/sensors), so iOS relaunches the app for the
     * recording's strap and keeps it paired; the recording itself is offered back, never resumed by itself. `iOSApp.swift` calls it from
     * its initializer.
     */
    fun enableBluetoothRestoration() {
        io.github.solcott.activitytracker.sensors.enableBluetoothRestoration()
    }

    /** Asks iOS to run each background task later. `iOSApp.swift` calls it when the app goes to the background. */
    fun scheduleBackgroundTasks() {
        IosBackgroundUploads.schedule()
        IosImportSaves.schedule()
        IosDataExports.schedule()
    }
}
