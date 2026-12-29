package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The app's chrome icons, each as a Material icon and an SF Symbol name (the iOS app's `AppIcon`, which `generateIosResources` writes from
 * these names). The `filled*` variants are the selected or active form; they default to the plain one.
 */
enum class AppIcon(
    val material: ImageVector,
    val sfSymbol: String,
    internal val filledMaterial: ImageVector = material,
    val filledSfSymbol: String = sfSymbol,
) {
    Back(Icons.AutoMirrored.Filled.ArrowBack, "chevron.backward"),
    Search(Icons.Filled.Search, "magnifyingglass"),
    /** The Explore tab: a compass, since its page is a map rather than a search. */
    Explore(MaterialIcons.Explore, "safari", MaterialIcons.ExploreFilled, "safari.fill"),
    Add(Icons.Filled.Add, "plus"),
    Minus(MaterialIcons.Remove, "minus"),
    Record(Icons.Filled.PlayArrow, "record.circle"),
    /** "● Live": the dot a live race's band and its Live badge lead with; drawn small (8–10dp, SF's small scale). */
    Live(MaterialIcons.Circle, "circle.fill"),
    ManualEntry(Icons.Filled.Edit, "square.and.pencil"),
    /** Bringing an activity file in: a page with an arrow, so it reads apart from [Add]'s plus beside it. */
    Import(MaterialIcons.UploadFile, "tray.and.arrow.down"),
    Settings(Icons.Filled.Settings, "gearshape"),
    Refresh(Icons.Filled.Refresh, "arrow.clockwise"),
    Send(Icons.AutoMirrored.Filled.Send, "arrow.up.circle.fill"),
    Clear(Icons.Filled.Clear, "xmark.circle.fill"),
    Calendar(Icons.Filled.DateRange, "calendar"),
    Check(Icons.Filled.Check, "checkmark"),
    Chevron(Icons.AutoMirrored.Filled.KeyboardArrowRight, "chevron.forward"),
    ChevronBack(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "chevron.backward"),
    ChevronDown(Icons.Filled.KeyboardArrowDown, "chevron.down"),
    ChevronUp(Icons.Filled.KeyboardArrowUp, "chevron.up"),
    Delete(Icons.Filled.Delete, "trash"),
    More(Icons.Filled.MoreVert, "ellipsis.circle"),
    Menu(Icons.Filled.Menu, "line.3.horizontal"),
    /** Hides and shows desktop's sidebar panel, in its toolbar. */
    Sidebar(MaterialIcons.Sidebar, "sidebar.left"),
    Pin(MaterialIcons.PushPin, "pin.fill"),
    Hide(MaterialIcons.VisibilityOff, "eye.slash"),
    Unhide(MaterialIcons.Visibility, "eye"),
    Ungroup(MaterialIcons.CallSplit, "arrow.branch"),
    Trim(MaterialIcons.ContentCut, "scissors"),
    Export(Icons.Filled.Share, "square.and.arrow.up"),
    /** Share a page's link (ui/share-link): the system share sheet on phones, Copy link on desktop and web. */
    Share(Icons.Filled.Share, "square.and.arrow.up"),
    Close(Icons.Filled.Close, "xmark"),
    /** A row's handle for dragging it to a new place in a list, as iOS draws one in edit mode. */
    DragHandle(MaterialIcons.DragHandle, "line.3.horizontal"),
    Location(Icons.Filled.Place, "location", Icons.Filled.Place, "location.fill"),
    /** A named place, such as a dive's site on its card: a pin on every platform, where [Location]'s iOS symbol is an arrow. */
    Place(Icons.Filled.Place, "mappin.and.ellipse"),
    /** Record's GPS signal ([AppGpsStatus]): looking for a fix. Each platform's own location icon, a target here and an arrow on iOS. */
    GpsSearching(MaterialIcons.LocationSearching, "location"),
    /** Record has a GPS fix. */
    GpsFixed(MaterialIcons.MyLocation, "location.fill"),
    /** Record lost its GPS fix. */
    GpsLost(MaterialIcons.LocationDisabled, "location.slash.fill"),
    /** How strong the GPS signal is, beside its icon: iOS lights the symbol's bars by its variable value. */
    SignalBars(MaterialIcons.SignalBars, "cellularbars"),
    /** A heart rate sensor ([AppHeartStatus]), filled while it is connected. */
    HeartRate(Icons.Filled.FavoriteBorder, "heart", Icons.Filled.Favorite, "heart.fill"),
    /** A heart rate sensor that stopped answering. */
    HeartRateLost(MaterialIcons.FavoriteOff, "heart.slash"),
    /** A sensor being connected to, after its icon. */
    Connecting(MaterialIcons.MoreHoriz, "ellipsis"),
    Lock(Icons.Filled.Lock, "lock.fill"),
    Public(MaterialIcons.Public, "globe"),
    /** A trail or segment riders say is closed (segments/trail-reports), drawn in the error colour beside "Closed". */
    Closed(MaterialIcons.Dangerous, "xmark.octagon.fill"),
    /** A danger to heed, such as a cave's overhead environment, on the dive sign's band. */
    Warning(MaterialIcons.Warning, "exclamationmark.triangle.fill"),
    /** A state that waits or a time that moved (Pending, Time changed), on a status badge. */
    Schedule(MaterialIcons.Schedule, "clock"),
    /** A thing put away (retired gear), on a status badge. */
    Archive(MaterialIcons.Archive, "archivebox"),
    /** Someone a club banned, on a status badge. */
    Block(MaterialIcons.Block, "nosign"),
    AddPhoto(Icons.Filled.Add, "photo.badge.plus"),
    Camera(MaterialIcons.PhotoCamera, "camera.fill"),
    /** A note that informs, such as why an import looks like a duplicate, in ink muted beside its words. */
    Info(Icons.Outlined.Info, "info.circle"),
    DropDown(Icons.Filled.ArrowDropDown, "chevron.up.chevron.down"),
    ExpandAll(MaterialIcons.UnfoldMore, "rectangle.expand.vertical"),
    Sort(MaterialIcons.SwapVert, "arrow.up.arrow.down"),
    CollapseAll(MaterialIcons.UnfoldLess, "rectangle.compress.vertical"),
    Expand(MaterialIcons.Fullscreen, "arrow.up.left.and.arrow.down.right"),
    Recenter(MaterialIcons.CenterFocusStrong, "scope"),
    ZoomIn(Icons.Filled.Add, "plus"),
    ZoomOut(MaterialIcons.Remove, "minus"),
    Like(
        Icons.Outlined.ThumbUp,
        "hand.thumbsup",
        Icons.Filled.ThumbUp,
        "hand.thumbsup.fill",
    ),
    /** Disagreeing with a suggestion, filled once chosen; [Like] is agreeing. */
    Dislike(MaterialIcons.ThumbDownOutline, "hand.thumbsdown", MaterialIcons.ThumbDown, "hand.thumbsdown.fill"),
    /** Choosing files to import. */
    AddFile(MaterialIcons.NoteAdd, "doc.badge.plus"),
    /** Telling others how a trail is now (a trail report). */
    Report(MaterialIcons.Feedback, "exclamationmark.bubble"),
    /** Choosing photos from the library. */
    Photos(MaterialIcons.PhotoLibrary, "photo.on.rectangle"),
    /** Photos from the athlete's own rides. */
    Ride(MaterialIcons.DirectionsBike, "bicycle"),
    /** What riders chose together, such as a trail detail they agreed on, and a detail only followers may see. */
    People(MaterialIcons.People, "person.2.fill"),
    /**
     * Find athletes, in the feed's and the athlete's own profile's bar: a person and a plus, so it reads apart from a search of the page.
     */
    FindPeople(MaterialIcons.PersonAdd, "person.badge.plus"),
    /**
     * A detail only mutuals may see: two people trading arrows, drawn here; SF Symbols has no such glyph, so iOS links the two people
     * instead.
     */
    Mutuals(MaterialIcons.Mutuals, "person.line.dotted.person.fill"),
    /** A list's filters, filled while any narrows it. */
    Filter(
        MaterialIcons.FilterList,
        "line.3.horizontal.decrease.circle",
        MaterialIcons.FilterList,
        "line.3.horizontal.decrease.circle.fill",
    ),
    Crown(MaterialIcons.Crown, "crown.fill"),
    /** A personal record, in the activity header's story and on an effort's row. */
    Trophy(MaterialIcons.EmojiEvents, "trophy.fill"),
    /** A top 3 leaderboard place, in the activity header's story and on an effort's row. */
    Medal(MaterialIcons.MilitaryTech, "medal.fill"),
    /** A goal met, in the activity header's story and under a card's figures (goals/goal-met-marks). */
    GoalMet(MaterialIcons.Flag, "flag.fill"),
    /** Segments ridden, in the activity header's story. */
    Segment(MaterialIcons.Landscape, "mountain.2.fill"),
    Repost(MaterialIcons.Repeat, "arrow.2.squarepath"),
    Series(MaterialIcons.Repeat, "repeat"),
    Quote(MaterialIcons.FormatQuote, "quote.bubble"),
    Comment(MaterialIcons.ChatBubbleOutline, "bubble.left"),
    Reply(MaterialIcons.Reply, "arrowshape.turn.up.left"),
    Star(MaterialIcons.StarBorder, "star", Icons.Filled.Star, "star.fill"),
    Feed(Icons.Outlined.Home, "house", Icons.Filled.Home, "house.fill"),
    Clubs(MaterialIcons.PeopleOutline, "person.3", MaterialIcons.People, "person.3.fill"),
    You(Icons.Outlined.Person, "person", Icons.Filled.Person, "person.fill"),
}
