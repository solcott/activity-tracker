package io.github.solcott.activitytracker.app.visibility

/**
 * The icon beside a tier's mark ([VisibilityTexts.markIcon]), one per tier so the shape says who before the word does: a globe for Public,
 * two people for Followers, two people trading arrows for Mutuals, and a lock for Only me. Each UI draws it as its own icon.
 */
enum class AudienceIcon {
    Public,
    Followers,
    Mutuals,
    OnlyMe,
}
