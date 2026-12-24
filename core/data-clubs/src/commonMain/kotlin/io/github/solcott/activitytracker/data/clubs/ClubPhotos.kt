package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef

// A club's photos (its avatar and cover, and its trail updates'), uploaded as the club.

/** Whether the athlete's session as [club] may upload photos; false with no session as it. */
internal suspend fun GroupSessions.canUploadPhotos(club: Did): Boolean = scope(club)?.let(::coversPhotos) ?: false

/**
 * Uploads a photo as [club]. A session whose grant doesn't cover it is refused first ([ClubPhotosScopeMissingException]): the host's own
 * `403` could read as the athlete no longer acting as the club, which drops the session.
 */
internal suspend fun GroupSessions.uploadPhoto(club: Did, bytes: ByteArray, mimeType: String): BlobRef {
    if (scope(club)?.let(::coversPhotos) == false) throw ClubPhotosScopeMissingException(club)
    return call(club) { it.uploadBlob(bytes, mimeType) }
}

private fun coversPhotos(scope: String): Boolean = scope.split(' ').any { it == AppScopes.CLUB_PHOTO_SCOPE || it == "blob:*/*" }
