package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser

/** Material icons the app needs from material-icons-extended, copied here rather than pulling in the whole set. */
@Suppress("LargeClass") // A table of path data.
internal object MaterialIcons {
    val StarBorder: ImageVector =
        materialIcon("Filled.StarBorder") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24z" +
                            "M12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Two bars (Material's DragHandle), a row's handle for dragging it to a new place in a list. */
    val DragHandle: ImageVector =
        materialIcon("Filled.DragHandle") {
            addPath(PathParser().parsePathString("M20,9H4v2h16V9zM4,15h16v-2H4V15z").toNodes(), fill = SolidColor(Color.Black))
        }

    /** A push pin (Material's PushPin), leading a pinned club thread. */
    val PushPin: ImageVector =
        materialIcon("Filled.PushPin") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M16,9V4l1,0c0.55,0 1,-0.45 1,-1v0c0,-0.55 -0.45,-1 -1,-1H7C6.45,2 6,2.45 6,3v0c0,0.55 0.45,1 1,1l1,0v5" +
                            "c0,1.66 -1.34,3 -3,3h0v2h5.97v7l1,1l1,-1v-7H19v-2h0C17.34,12 16,10.66 16,9z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Scissors (Material's ContentCut), for trimming an activity's start or end. */
    val ContentCut: ImageVector =
        materialIcon("Filled.ContentCut") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M9.64,7.64c0.23,-0.5 0.36,-1.05 0.36,-1.64 0,-2.21 -1.79,-4 -4,-4S2,3.79 " +
                            "2,6s1.79,4 4,4c0.59,0 1.14,-0.13 1.64,-0.36L10,12l-2.36,2.36C7.14,14.13 6.59,14 " +
                            "6,14c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4c0,-0.59 -0.13,-1.14 " +
                            "-0.36,-1.64L12,14l7,7h3v-1L9.64,7.64zM6,8c-1.1,0 -2,-0.89 -2,-2s0.9,-2 2,-2 " +
                            "2,0.89 2,2 -0.9,2 -2,2zM6,20c-1.1,0 -2,-0.89 -2,-2s0.9,-2 2,-2 2,0.89 2,2 " +
                            "-0.9,2 -2,2zM12,12.5c-0.28,0 -0.5,-0.22 -0.5,-0.5s0.22,-0.5 0.5,-0.5 0.5,0.22 " +
                            "0.5,0.5 -0.22,0.5 -0.5,0.5zM19,3l-6,6 2,2 7,-7L22,3z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A globe (Material's Public), marking a detail everyone may see. */
    val Public: ImageVector =
        materialIcon("Filled.Public") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                            "M11,19.93c-3.95,-0.49 -7,-3.85 -7,-7.93 0,-0.62 0.08,-1.21 0.21,-1.79L9,15v1c0,1.1 0.9,2 2,2v1.93z" +
                            "M17.9,17.39c-0.26,-0.81 -1,-1.39 -1.9,-1.39h-1v-3c0,-0.55 -0.45,-1 -1,-1H8v-2h2c0.55,0 1,-0.45 1,-1V7h2" +
                            "c1.1,0 2,-0.9 2,-2v-0.41c2.93,1.19 5,4.06 5,7.41 0,2.08 -0.8,3.97 -2.1,5.39z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A filled crown on Material's 24-unit grid (the Mayor's mark), drawn here since the legacy Material set has none. */
    val Crown: ImageVector =
        materialIcon("Filled.Crown") {
            addPath(
                PathParser().parsePathString("M5,16L3,6l5.5,4.5L12,4l3.5,6.5L21,6l-2,10H5zM5,18h14v2H5z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A cup (Material's EmojiEvents), a personal record. */
    val EmojiEvents: ImageVector =
        materialIcon("Filled.EmojiEvents") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M19,5h-2V3H7v2H5C3.9,5 3,5.9 3,7v1c0,2.55 1.92,4.63 4.39,4.94c0.63,1.5 1.98,2.63 3.61,2.96V19H7v2h10v-2h-4v-3.1" +
                            "c1.63,-0.33 2.98,-1.46 3.61,-2.96C19.08,12.63 21,10.55 21,8V7C21,5.9 20.1,5 19,5z" +
                            "M5,8V7h2v3.82C5.84,10.4 5,9.3 5,8z" +
                            "M19,8c0,1.3 -0.84,2.4 -2,2.82V7h2V8z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A flag (Material's Flag), a goal met. */
    val Flag: ImageVector =
        materialIcon("Filled.Flag") {
            addPath(PathParser().parsePathString("M14.4,6L14,4H5v17h2v-7h5.6l0.4,2h7V6z").toNodes(), fill = SolidColor(Color.Black))
        }

    /** Mountains (Material's Landscape), segments ridden. */
    val Landscape: ImageVector =
        materialIcon("Filled.Landscape") {
            addPath(
                PathParser().parsePathString("M14,6l-3.75,5 2.85,3.8 -1.6,1.2C9.81,13.75 7,10 7,10l-6,8h22L14,6z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** An octagon with a cross (Material's Dangerous), the closed-trail mark iOS draws as `xmark.octagon.fill`. */
    val Dangerous: ImageVector =
        materialIcon("Filled.Dangerous") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M15.73,3H8.27L3,8.27v7.46L8.27,21h7.46L21,15.73V8.27L15.73,3z" +
                            "M17,15.74L15.74,17L12,13.26L8.26,17L7,15.74L10.74,12L7,8.26L8.26,7" +
                            "L12,10.74L15.74,7L17,8.26L13.26,12L17,15.74z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Material's Warning: an exclamation mark in a triangle, the overhead band's sign (cave-dive-sites). */
    val Warning: ImageVector =
        materialIcon("Filled.Warning") {
            addPath(
                PathParser().parsePathString("M1,21h22L12,2 1,21zM13,18h-2v-2h2v2zM13,14h-2v-4h2v4z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val Repeat: ImageVector =
        materialIcon("Filled.Repeat") {
            addPath(
                PathParser().parsePathString("M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val ChatBubbleOutline: ImageVector =
        materialIcon("Filled.ChatBubbleOutline") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M20,2L4,2c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2zM20,16L6,16l-2,2L4,4h16v12z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A curved arrow back (Material's Reply), a comment's Reply. */
    val Reply: ImageVector =
        materialIcon("AutoMirrored.Filled.Reply", autoMirror = true) {
            addPath(
                PathParser().parsePathString("M10,9V5l-7,7 7,7v-4.1c5,0 8.5,1.6 11,5.1 -1,-5 -4,-10 -11,-11z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val FormatQuote: ImageVector =
        materialIcon("Filled.FormatQuote") {
            addPath(
                PathParser().parsePathString("M6,17h3l2,-4L11,7L5,7v6h3zM14,17h3l2,-4L19,7h-6v6h3z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val Fullscreen: ImageVector =
        materialIcon("Filled.Fullscreen") {
            addPath(
                PathParser()
                    .parsePathString("M7,14L5,14v5h5v-2L7,17v-3zM5,10h2L7,7h3L10,5L5,5v5zM17,17h-3v2h5v-5h-2v3zM14,5v2h3v3h2L19,5h-5z")
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val SwapVert: ImageVector =
        materialIcon("Filled.SwapVert") {
            addPath(
                PathParser().parsePathString("M16,17.01V10h-2v7.01h-3L15,21l4,-3.99h-3zM9,3L5,6.99h3V14h2V6.99h3L9,3z").toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /**
     * A filled dot (Material's Circle, its radius 8 of the 24 rather than 10), the mark of something live: a race open for racing. At a
     * badge's 14dp it is a dot of about 9dp, as SF's small `circle.fill` beside a caption.
     */
    val Circle: ImageVector =
        materialIcon("Filled.Circle") {
            addPath(PathParser().parsePathString("M12,4a8,8 0,1 1,0 16a8,8 0,1 1,0 -16z").toNodes(), fill = SolidColor(Color.Black))
        }

    val Remove: ImageVector =
        materialIcon("Filled.Remove") {
            addPath(PathParser().parsePathString("M19,13H5v-2h14v2z").toNodes(), fill = SolidColor(Color.Black))
        }

    /** A camera (Material's PhotoCamera), for taking a photo while recording. */
    val PhotoCamera: ImageVector =
        materialIcon("Filled.PhotoCamera") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,12m-3.2,0a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0" +
                            "M9,2L7.17,4L4,4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2" +
                            "L22,6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2L9,2z" +
                            "M12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val CenterFocusStrong: ImageVector =
        materialIcon("Filled.CenterFocusStrong") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4z" +
                            "M5,15L3,15v4c0,1.1 0.9,2 2,2h4v-2L5,19v-4zM5,5h4L9,3L5,3c-1.1,0 -2,0.9 -2,2v4h2L5,5z" +
                            "M19,3h-4v2h4v4h2L21,5c0,-1.1 -0.9,-2 -2,-2zM19,19h-4v2h4c1.1,0 2,-0.9 2,-2v-4h-2v4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A compass in outline (Material's outlined Explore), for the Explore tab. */
    val Explore: ImageVector =
        materialIcon("Outlined.Explore") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                            "M12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z" +
                            "M6.5,17.5l7.51,-3.49L17.5,6.5 9.99,9.99 6.5,17.5z" +
                            "M12,10.9c0.61,0 1.1,0.49 1.1,1.1s-0.49,1.1 -1.1,1.1 -1.1,-0.49 -1.1,-1.1 0.49,-1.1 1.1,-1.1z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            )
        }

    /** A filled compass (Material's Explore), for the chosen Explore tab. */
    val ExploreFilled: ImageVector =
        materialIcon("Filled.Explore") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,10.9c-0.61,0 -1.1,0.49 -1.1,1.1s0.49,1.1 1.1,1.1c0.61,0 1.1,-0.49 1.1,-1.1s-0.49,-1.1 -1.1,-1.1z" +
                            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                            "M14.19,14.19L6,18l3.81,-8.19L18,6l-3.81,8.19z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            )
        }

    /** A person and a plus (Material's PersonAdd), for finding athletes to follow. */
    val PersonAdd: ImageVector =
        materialIcon("Filled.PersonAdd") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M15,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4z" +
                            "M6,10L6,7L4,7v3L1,10v2h3v3h2v-3h3v-2L6,10z" +
                            "M15,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val UnfoldMore: ImageVector =
        materialIcon("Filled.UnfoldMore") {
            materialPath {
                moveTo(12f, 5.83f)
                lineTo(15.17f, 9f)
                lineToRelative(1.41f, -1.41f)
                lineTo(12f, 3f)
                lineTo(7.41f, 7.59f)
                lineTo(8.83f, 9f)
                lineTo(12f, 5.83f)
                close()
                moveTo(12f, 18.17f)
                lineTo(8.83f, 15f)
                lineToRelative(-1.41f, 1.41f)
                lineTo(12f, 21f)
                lineToRelative(4.59f, -4.59f)
                lineTo(15.17f, 15f)
                lineTo(12f, 18.17f)
                close()
            }
        }

    val UnfoldLess: ImageVector =
        materialIcon("Filled.UnfoldLess") {
            materialPath {
                moveTo(7.41f, 18.59f)
                lineTo(8.83f, 20f)
                lineTo(12f, 16.83f)
                lineTo(15.17f, 20f)
                lineToRelative(1.41f, -1.41f)
                lineTo(12f, 14f)
                lineToRelative(-4.59f, 4.59f)
                close()
                moveTo(16.59f, 5.41f)
                lineTo(15.17f, 4f)
                lineTo(12f, 7.17f)
                lineTo(8.83f, 4f)
                lineTo(7.41f, 5.41f)
                lineTo(12f, 10f)
                lineToRelative(4.59f, -4.59f)
                close()
            }
        }

    val CallSplit: ImageVector =
        materialIcon("Filled.CallSplit") {
            materialPath {
                moveTo(14f, 4f)
                lineToRelative(2.29f, 2.29f)
                lineToRelative(-2.88f, 2.88f)
                lineToRelative(1.42f, 1.42f)
                lineToRelative(2.88f, -2.88f)
                lineTo(20f, 10f)
                lineTo(20f, 4f)
                close()
                moveTo(10f, 4f)
                lineTo(4f, 4f)
                verticalLineToRelative(6f)
                lineToRelative(2.29f, -2.29f)
                lineToRelative(4.71f, 4.7f)
                lineTo(11f, 20f)
                horizontalLineToRelative(2f)
                verticalLineToRelative(-8.41f)
                lineToRelative(-5.29f, -5.3f)
                close()
            }
        }

    val Visibility: ImageVector =
        materialIcon("Filled.Visibility") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5c-1.73,-4.39 -6,-7.5 -11,-7.5z" +
                            "M12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z" +
                            "M12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val VisibilityOff: ImageVector =
        materialIcon("Filled.VisibilityOff") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,7c2.76,0 5,2.24 5,5 0,0.65 -0.13,1.26 -0.36,1.83l2.92,2.92c1.51,-1.26 2.7,-2.89 3.43,-4.75" +
                            " -1.73,-4.39 -6,-7.5 -11,-7.5 -1.4,0 -2.74,0.25 -3.98,0.7l2.16,2.16C10.74,7.13 11.35,7 12,7z" +
                            "M2,4.27l2.28,2.28 0.46,0.46C3.08,8.3 1.78,10.02 1,12c1.73,4.39 6,7.5 11,7.5 1.55,0 3.03,-0.3 4.38,-0.84" +
                            "l0.42,0.42L19.73,22 21,20.73 3.27,3 2,4.27z" +
                            "M7.53,9.8l1.55,1.55c-0.05,0.21 -0.08,0.43 -0.08,0.65 0,1.66 1.34,3 3,3 0.22,0 0.44,-0.03 0.65,-0.08" +
                            "l1.55,1.55c-0.67,0.33 -1.41,0.53 -2.2,0.53 -2.76,0 -5,-2.24 -5,-5 0,-0.79 0.2,-1.53 0.53,-2.2z" +
                            "M11.84,9.02l3.15,3.15 0.02,-0.16c0,-1.66 -1.34,-3 -3,-3l-0.17,0.01z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A thumb down (Material's outlined ThumbDown), for disagreeing with a suggestion. */
    val ThumbDownOutline: ImageVector =
        materialIcon("Filled.ThumbDownOutline") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M15,3L6,3c-0.83,0 -1.54,0.5 -1.84,1.22l-3.02,7.05c-0.09,0.23 -0.14,0.47 -0.14,0.73v2c0,1.1 0.9,2" +
                            " 2,2h6.31l-0.95,4.57 -0.03,0.32c0,0.41 0.17,0.79 0.44,1.06L9.83,23l6.59,-6.59c0.36,-0.36 0.58,-0.86" +
                            " 0.58,-1.41L17,5c0,-1.1 -0.9,-2 -2,-2z" +
                            "M15,15l-4.34,4.34L12,14L3,14v-2l3,-7h9v10zM19,3h4v12h-4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A thumb down (Material's ThumbDown), filled once chosen. */
    val ThumbDown: ImageVector =
        materialIcon("Filled.ThumbDown") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M15,3H6c-0.83,0 -1.54,0.5 -1.84,1.22l-3.02,7.05c-0.09,0.23 -0.14,0.47 -0.14,0.73v2c0,1.1 0.9,2" +
                            " 2,2h6.31l-0.95,4.57 -0.03,0.32c0,0.41 0.17,0.79 0.44,1.06L9.83,23l6.59,-6.59c0.36,-0.36 0.58,-0.86" +
                            " 0.58,-1.41V5c0,-1.1 -0.9,-2 -2,-2z" +
                            "M19,3v12h4V3h-4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A page with a plus (Material's NoteAdd), for choosing files to import. */
    val NoteAdd: ImageVector =
        materialIcon("Filled.NoteAdd") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M14,2L6,2c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2L18,22c1.1,0 2,-0.9 2,-2L20,8l-6,-6z" +
                            "M16,16h-3v3h-2v-3L8,16v-2h3v-3h2v3h3v2zM13,9L13,3.5L18.5,9L13,9z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A page with an arrow up into it (Material's UploadFile), for bringing a file into the app. */
    val UploadFile: ImageVector =
        materialIcon("Filled.UploadFile") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M14,2H6C4.9,2 4.01,2.9 4.01,4L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8L14,2z" +
                            "M18,20H6V4h7v5h5V20zM8,15.01l1.41,1.41L11,14.84V19h2v-4.16l1.59,1.59L16,15.01L12.01,11L8,15.01z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A speech bubble with an exclamation mark (Material's Feedback), for telling others how a trail is. */
    val Feedback: ImageVector =
        materialIcon("Filled.Feedback") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M20,2L4,2c-1.1,0 -1.99,0.9 -1.99,2L2,22l4,-4h14c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2z" +
                            "M13,14h-2v-2h2v2zM13,10h-2L11,6h2v4z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Stacked photos (Material's PhotoLibrary), for choosing photos from the library. */
    val PhotoLibrary: ImageVector =
        materialIcon("Filled.PhotoLibrary") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M22,16V4c0,-1.1 -0.9,-2 -2,-2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2z" +
                            "M11,12l2.03,2.71L16,11l4,5H8l3,-4zM2,6v14c0,1.1 0.9,2 2,2h14v-2H4V6H2z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A bicycle (Material's DirectionsBike), for photos from the athlete's rides. */
    val DirectionsBike: ImageVector =
        materialIcon("Filled.DirectionsBike") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M15.5,5.5c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2z" +
                            "M5,12c-2.8,0 -5,2.2 -5,5s2.2,5 5,5 5,-2.2 5,-5 -2.2,-5 -5,-5z" +
                            "M5,20.5c-1.9,0 -3.5,-1.6 -3.5,-3.5s1.6,-3.5 3.5,-3.5 3.5,1.6 3.5,3.5 -1.6,3.5 -3.5,3.5z" +
                            "M10.8,10.5l2.4,-2.4 0.8,0.8c1.3,1.3 3,2.1 5.1,2.1L19.1,9c-1.5,0 -2.7,-0.6" +
                            " -3.6,-1.5l-1.9,-1.9c-0.5,-0.4 -1,-0.6 -1.6,-0.6s-1.1,0.2 -1.4,0.6L7.8,8.4c-0.4,0.4 -0.6,0.9" +
                            " -0.6,1.4 0,0.6 0.2,1.1 0.6,1.4L11,14v5h2v-6.2l-2.2,-2.3z" +
                            "M19,12c-2.8,0 -5,2.2 -5,5s2.2,5 5,5 5,-2.2 5,-5 -2.2,-5 -5,-5z" +
                            "M19,20.5c-1.9,0 -3.5,-1.6 -3.5,-3.5s1.6,-3.5 3.5,-3.5 3.5,1.6 3.5,3.5 -1.6,3.5 -3.5,3.5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Two people (Material's People), for what riders chose together and the Clubs tab while chosen. */
    val People: ImageVector =
        materialIcon("Filled.People") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3z" +
                            "M8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3z" +
                            "M8,13c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z" +
                            "M16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Two people trading arrows on Material's 24-unit grid, for a detail only mutuals may see; Material has no such icon. */
    val Mutuals: ImageVector =
        materialIcon("Filled.Mutuals") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M4.5,5.5a2.5,2.5 0,1 0,0 5a2.5,2.5 0,1 0,0 -5z" +
                            "M0.5,19v-1.5c0,-2 2.5,-3.5 4,-3.5s4,1.5 4,3.5V19z" +
                            "M19.5,5.5a2.5,2.5 0,1 0,0 5a2.5,2.5 0,1 0,0 -5z" +
                            "M15.5,19v-1.5c0,-2 2.5,-3.5 4,-3.5s4,1.5 4,3.5V19z" +
                            "M9.5,7H12.5V5.75L14.5,7.5L12.5,9.25V8H9.5z" +
                            "M14.5,11H11.5V9.75L9.5,11.5L11.5,13.25V12H14.5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** People outlined (Material's PeopleOutline), the Clubs tab. */
    val PeopleOutline: ImageVector =
        materialIcon("Outlined.PeopleOutline") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M16.5,13c-1.2,0 -3.07,0.34 -4.5,1 -1.43,-0.67 -3.3,-1 -4.5,-1C5.33,13 1,14.08 1,16.25V19h22v-2.75" +
                            "c0,-2.17 -4.33,-3.25 -6.5,-3.25z" +
                            "M12.5,17.5h-10v-1.25c0,-0.54 2.56,-1.75 5,-1.75s5,1.21 5,1.75v1.25z" +
                            "M21.5,17.5H14v-1.25c0,-0.46 -0.2,-0.86 -0.52,-1.22 0.88,-0.3 1.96,-0.53 3.02,-0.53" +
                            " 2.44,0 5,1.21 5,1.75v1.25z" +
                            "M7.5,12c1.93,0 3.5,-1.57 3.5,-3.5S9.43,5 7.5,5 4,6.57 4,8.5 5.57,12 7.5,12z" +
                            "M7.5,6.5c1.1,0 2,0.9 2,2s-0.9,2 -2,2 -2,-0.9 -2,-2 0.9,-2 2,-2z" +
                            "M16.5,12c1.93,0 3.5,-1.57 3.5,-3.5S18.43,5 16.5,5 13,6.57 13,8.5s1.57,3.5 3.5,3.5z" +
                            "M16.5,6.5c1.1,0 2,0.9 2,2s-0.9,2 -2,2 -2,-0.9 -2,-2 0.9,-2 2,-2z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Lines narrowing (Material's FilterList), for a list's filters. */
    val FilterList: ImageVector =
        materialIcon("Filled.FilterList") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M10,18h4v-2h-4v2zM3,6v2h18L21,6L3,6zM6,13h12v-2L6,11v2z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A clock (Material's Schedule), for a state that waits or a time that moved: Pending, Time changed. */
    val Schedule: ImageVector =
        materialIcon("Filled.Schedule") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2z" +
                            "M12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z" +
                            "M12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** An archive box (Material's Archive), for a thing put away: retired gear. */
    val Block: ImageVector =
        materialIcon("Filled.Block") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                            "M4,12c0,-4.42 3.58,-8 8,-8 1.85,0 3.55,0.63 4.9,1.69L5.69,16.9C4.63,15.55 4,13.85 4,12z" +
                            "M12,20c-1.85,0 -3.55,-0.63 -4.9,-1.69L18.31,7.1C19.37,8.45 20,10.15 20,12c0,4.42 -3.58,8 -8,8z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    val Archive: ImageVector =
        materialIcon("Filled.Archive") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M20.54,5.23l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6c-0.47,0 -0.88,0.21 -1.16,0.55L3.46,5.23" +
                            "C3.17,5.57 3,6.02 3,6.5V19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5c0,-0.48 -0.17,-0.93 -0.46,-1.27z" +
                            "M12,17.5L6.5,12H10v-2h4v2h3.5L12,17.5zM5.12,5l0.81,-1h12l0.94,1H5.12z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /**
     * A window with its sidebar pane at the start, as SF Symbols' sidebar.left: desktop's toolbar button that hides and shows the panel.
     */
    val Sidebar: ImageVector =
        materialIcon("Outlined.Sidebar") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M4,4h16c1.1,0 2,0.9 2,2v12c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2V6c0,-1.1 0.9,-2 2,-2z" +
                            "M4,6v12h4.5V6H4zM10.5,6v12H20V6h-9.5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            )
        }

    /** An empty target (Material's LocationSearching): no GPS fix yet. */
    val LocationSearching: ImageVector =
        materialIcon("Filled.LocationSearching") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94V1h-2v2.06C6.83,3.52 3.52,6.83 3.06,11H1v2h2.06" +
                            "c0.46,4.17 3.77,7.48 7.94,7.94V23h2v-2.06" +
                            "c4.17,-0.46 7.48,-3.77 7.94,-7.94H23v-2h-2.06zM12,19c-3.87,0 -7,-3.13 -7,-7" +
                            "s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A target with its centre (Material's MyLocation): a GPS fix. */
    val MyLocation: ImageVector =
        materialIcon("Filled.MyLocation") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4z" +
                            "M20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94V1h-2v2.06C6.83,3.52 3.52,6.83 3.06,11H1v2h2.06" +
                            "c0.46,4.17 3.77,7.48 7.94,7.94V23h2v-2.06" +
                            "c4.17,-0.46 7.48,-3.77 7.94,-7.94H23v-2h-2.06zM12,19c-3.87,0 -7,-3.13 -7,-7" +
                            "s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** A target crossed out (Material's LocationDisabled): the GPS fix is lost. */
    val LocationDisabled: ImageVector =
        materialIcon("Filled.LocationDisabled") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94V1h-2v2.06c-1.13,0.12 -2.19,0.46 -3.16,0.97l1.5,1.5" +
                            "C10.16,5.19 11.06,5 12,5c3.87,0 7,3.13 7,7" +
                            "c0,0.94 -0.19,1.84 -0.52,2.65l1.5,1.5c0.5,-0.96 0.84,-2.02 0.97,-3.15H23v-2h-2.06z" +
                            "M3,4.27l2.04,2.04C3.97,7.62 3.25,9.23 3.06,11H1v2h2.06c0.46,4.17 3.77,7.48 7.94,7.94V23h2v-2.06" +
                            "c1.77,-0.2 3.38,-0.91 4.69,-1.98" +
                            "L19.73,21 21,19.73 4.27,3 3,4.27z" +
                            "M16.27,17.54C15.09,18.45 13.61,19 12,19c-3.87,0 -7,-3.13 -7,-7 0,-1.61 0.55,-3.09 1.46,-4.27l9.81,9.81z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Three rising bars (Material's SignalCellularAlt). */
    val SignalBars: ImageVector =
        materialIcon("Filled.SignalBars") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M17,4h3v16h-3zM5,14h3v6H5zM11,9h3v11h-3z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** The lowest of [SignalBars]' three (Material's SignalCellularAlt1Bar), drawn over them. */
    val SignalBarsWeak: ImageVector =
        materialIcon("Filled.SignalBarsWeak") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M5,14h3v6H5z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /** Three dots in a row (Material's MoreHoriz). */
    val MoreHoriz: ImageVector =
        materialIcon("Filled.MoreHoriz") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z" +
                            "M18,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z" +
                            "M12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }

    /**
     * A heart crossed out. Material has none, so this is its FavoriteBorder cut by the slash its other "off" icons carry, as SF Symbols'
     * heart.slash.
     */
    val FavoriteOff: ImageVector =
        materialIcon("Filled.FavoriteOff") {
            addPath(
                PathParser()
                    .parsePathString(
                        "M4.27,7.1C4.1,7.52 4,8 4,8.5C4,11.39 7.14,14.24 11.9,18.55L12,18.65L12.1,18.55" +
                            "C12.77,17.95 13.4,17.37 13.99,16.82L15.41,18.24C14.79,18.81 14.14,19.41 13.45,20.03L12,21.35L10.55,20.04" +
                            "C5.4,15.36 2,12.28 2,8.5C2,7.44 2.29,6.45 2.8,5.63zM22,8.5C22,10.91 20.62,13.03 18.29,15.46L16.87,14.04" +
                            "C18.85,11.99 20,10.25 20,8.5C20,6.5 18.5,5 16.5,5C14.96,5 13.46,5.99 12.94,7.36L11.07,7.36" +
                            "C10.58,6.09 9.26,5.15 7.85,5.02L6.03,3.2C6.49,3.07 6.99,3 7.5,3C9.24,3 10.91,3.81 12,5.09" +
                            "C13.09,3.81 14.76,3 16.5,3C19.58,3 22,5.42 22,8.5zM2.81,2.81L1.39,4.22 19.78,22.61 21.19,21.19z",
                    )
                    .toNodes(),
                fill = SolidColor(Color.Black),
            )
        }
}
