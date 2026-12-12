package io.github.solcott.activitytracker.data.clubs

import androidx.compose.runtime.Immutable

/**
 * One of the athlete's clubs as a shell's sidebar lists it (ui/ios-native-shell's Your clubs): its DID, name and logo, and how many threads
 * of its Discussions' first page moved since the athlete last opened them on this device ([unread]); null while unknown or when its threads
 * couldn't be read, so no badge shows rather than a wrong 0.
 */
@Immutable data class SidebarClub(val did: String, val name: String, val avatar: String?, val unread: Int?)
