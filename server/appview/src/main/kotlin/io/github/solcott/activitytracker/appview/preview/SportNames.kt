package io.github.solcott.activitytracker.appview.preview

import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * The English names the apps give sports, read from the apps' own `strings.xml` (`:ui-resources`, copied into the AppView's resources at
 * build time as `preview/strings.xml`), so a preview names a ride as the app does (feed/link-previews). It follows `LabelText`'s rules: a
 * sub-sport's own name, else its sport's, else the token capitalized, since sports are an open enum.
 */
internal class SportNames(private val strings: Map<String, String>) {
    /** An activity's type: "Mountain Bike Ride", "Run". */
    fun activityType(sport: String, subSport: String?): String =
        subSport?.let { strings["sub_sport_${sport}_$it"] } ?: strings["sport_$sport"] ?: capitalized(sport)

    /** A segment's sport: "Ride", "Run". */
    fun segmentSport(sport: String): String = strings["segment_sport_$sport"] ?: strings["sport_$sport"] ?: capitalized(sport)

    private fun capitalized(token: String) = token.replaceFirstChar { it.uppercase() }

    companion object {
        private const val RESOURCE = "preview/strings.xml"

        /** The names from the copied `strings.xml`, or none (every sport then reads as its token) when the build left it out. */
        val bundled: SportNames by lazy {
            val stream = SportNames::class.java.classLoader.getResourceAsStream(RESOURCE) ?: return@lazy SportNames(emptyMap())
            SportNames(stream.use(::parse))
        }

        /** The `sport_`, `sub_sport_` and `segment_sport_` strings of an Android-style `strings.xml`. */
        fun parse(stream: java.io.InputStream): Map<String, String> {
            val factory =
                DocumentBuilderFactory.newInstance().apply {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    isExpandEntityReferences = false
                }
            val nodes = factory.newDocumentBuilder().parse(stream).getElementsByTagName("string")
            return (0 until nodes.length)
                .map { nodes.item(it) as Element }
                .map { it.getAttribute("name") to it.textContent }
                .filter { (name, _) -> PREFIXES.any(name::startsWith) }
                .associate { (name, text) -> name to text.replace("\\'", "'").replace("\\\"", "\"") }
        }

        private val PREFIXES = listOf("sport_", "sub_sport_", "segment_sport_")
    }
}
