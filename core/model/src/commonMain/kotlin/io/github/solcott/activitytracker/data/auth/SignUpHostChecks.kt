package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable

/** What a host's check found. */
@Immutable data class HostCheck(val privateData: PrivateData, val signUp: SignUpMethod)

/** Whether a host keeps private data: it serves Spaces (a probe of a space method, as session start asks). */
enum class PrivateData {
    Kept,
    PublicOnly,

    /** Its probe couldn't tell, such as a host that answers only signed-in calls ([probeSpacesSupport]). */
    Unchecked,
}

/** How signing up at a host works. */
enum class SignUpMethod {
    /** Its authorization server offers `prompt=create`: the athlete signs up in the browser and comes back signed in. */
    InBrowser,

    /** It doesn't: its own sign-up page opens, and the athlete signs in once the account exists. */
    HostPage,

    /** Its authorization server didn't answer; Sign up tries OAuth and falls back to the page. */
    Unchecked,
}

/** An ATProto host someone can create an account at (auth/create-account): its [name], its PDS's [url] and its own [signUpPage]. */
@Immutable data class SignUpHost(val name: String, val url: String, val signUpPage: String)
