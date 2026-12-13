package io.github.solcott.activitytracker.app.nav

import androidx.compose.ui.unit.Dp

/** How desktop's panel shows at a width (ui/app-shell). */
internal enum class PanelForm {
    /** 220dp, the destinations and Your clubs named: from 840dp. */
    Expanded,

    /** A 64dp column of icons, each with a tooltip: under 840dp. */
    Icons,

    /** Hidden by the athlete, at any width. */
    Hidden;

    companion object {
        fun of(width: Dp, hidden: Boolean): PanelForm =
            when {
                hidden -> Hidden
                width >= PANEL_EXPANDED_MIN -> Expanded
                else -> Icons
            }
    }
}
