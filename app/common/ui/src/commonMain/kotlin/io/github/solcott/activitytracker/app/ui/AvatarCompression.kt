package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.profile.EditProfileLimits

/**
 * [image] (any format the platform decodes) as a JPEG no larger than [maxPixels] on its longer side. The iOS app makes its own with the
 * same FileKit call this makes on Android and desktop (`IosApp.compressAvatar`).
 */
expect suspend fun compressAvatar(image: ByteArray, maxPixels: Int, quality: Int): ByteArray

/**
 * [compressAvatar] at [quality], and again at each of [EditProfileLimits.avatarLowerQualities] below it while the JPEG is over [maxBytes]
 * (profile/private-details); the last is kept whatever its size. The iOS app's `IosApp.compressAvatar` takes the same steps.
 */
internal suspend fun compressAvatarWithin(
    image: ByteArray,
    maxPixels: Int,
    quality: Int,
    maxBytes: Int = EditProfileLimits.avatarBytes,
): ByteArray {
    var jpeg = compressAvatar(image, maxPixels, quality)
    for (lower in EditProfileLimits.avatarLowerQualities) {
        if (jpeg.size <= maxBytes) break
        if (lower < quality) jpeg = compressAvatar(image, maxPixels, lower)
    }
    return jpeg
}
