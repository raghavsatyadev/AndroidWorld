package io.github.raghavsatyadev.androidworld.desktop.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A tab inside an [Area]. Areas with a single section show no tab row. */
enum class Section(val label: String) {
    Overview("Home"),
    Remote("Remote & Controls"),
    Installed("Installed"),
    Display("Display"),
    Developer("Developer"),
    Region("Region"),
    Network("Network"),
    Links("Deep links"),
    Share("Share"),
    Inspector("Inspector"),
    Emulator("Emulator"),
    Logcat("Logcat"),
    Files("Files"),
    Avds("Emulators"),
    Commands("Commands"),
    Dumpsys("dumpsys"),
    Terminal("Shell"),
    Properties("Properties"),
    DeviceSettings("Settings"),
    Services("Services"),
    PersonalData("Personal data"),
    General("General"),
}

/** Visual rail cluster so destinations read in calm groups instead of one undifferentiated column. */
enum class RailGroup { LiveDevice, Workspace, Engineering, AppSettings }

/**
 * A top-level rail destination, grouping related [Section]s so the rail stays scannable.
 * Unselected icons use `Icons.Outlined.*` and selected icons step up to `Icons.Rounded.*`.
 */
enum class Area(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val sections: List<Section>,
    val group: RailGroup,
) {
    Device(
        "Home",
        Icons.Outlined.PhoneAndroid,
        Icons.Rounded.PhoneAndroid,
        listOf(Section.Overview, Section.Remote),
        RailGroup.LiveDevice,
    ),
    Screen(
        "Screen",
        Icons.Outlined.ScreenShare,
        Icons.Rounded.ScreenShare,
        listOf(Section.Share, Section.Inspector, Section.Emulator),
        RailGroup.LiveDevice,
    ),
    Apps("Apps", Icons.Outlined.Apps, Icons.Rounded.Apps, listOf(Section.Installed), RailGroup.Workspace),
    Files("Files", Icons.Outlined.Folder, Icons.Rounded.Folder, listOf(Section.Files), RailGroup.Workspace),
    PersonalData("Data", Icons.Outlined.Contacts, Icons.Rounded.Contacts, listOf(Section.PersonalData), RailGroup.Workspace),
    Logcat("Logcat", Icons.AutoMirrored.Outlined.Notes, Icons.AutoMirrored.Rounded.Notes, listOf(Section.Logcat), RailGroup.Workspace),
    Controls(
        "Controls",
        Icons.Outlined.Tune,
        Icons.Rounded.Tune,
        listOf(Section.Display, Section.Developer, Section.Region, Section.Network, Section.Links),
        RailGroup.Engineering,
    ),
    System(
        "System",
        Icons.Outlined.Memory,
        Icons.Rounded.Memory,
        listOf(Section.Properties, Section.DeviceSettings, Section.Services),
        RailGroup.Engineering,
    ),
    Commands(
        "Commands",
        Icons.Outlined.Terminal,
        Icons.Rounded.Terminal,
        listOf(Section.Commands, Section.Terminal, Section.Dumpsys),
        RailGroup.Engineering,
    ),
    Emulators("Emulators", Icons.Outlined.Devices, Icons.Rounded.Devices, listOf(Section.Avds), RailGroup.Engineering),
    Settings("Settings", Icons.Outlined.Settings, Icons.Rounded.Settings, listOf(Section.General), RailGroup.AppSettings),
}

/** Where the user is: an area and the section shown in it. */
data class Location(val area: Area, val section: Section) {
    init {
        require(section in area.sections) { "$section is not in $area" }
    }

    /** Stored as `Area/Section`, e.g. `Apps/Installed`. */
    fun encode(): String = "${area.name}/${section.name}"

    companion object {
        val Start = Location(Area.Device, Section.Overview)

        /** Older builds stored `ScreenShare`; unknown or stale values fall back to [Start]. */
        fun decode(value: String?): Location {
            if (value == null) return Start
            val areaName = value.substringBefore('/').let { if (it == "ScreenShare") Area.Screen.name else it }
            val area = Area.entries.firstOrNull { it.name == areaName } ?: return Start
            val section = area.sections.firstOrNull { it.name == value.substringAfter('/', "") } ?: area.sections.first()
            return Location(area, section)
        }
    }
}

/**
 * Navigation state, kept out of composables. Each area remembers its last section, so coming back
 * to an area lands where the user left it. [persist] receives every change.
 */
class Navigator(initial: Location, private val persist: (Location) -> Unit = {}) {
    private val _location = MutableStateFlow(initial)
    val location: StateFlow<Location> = _location.asStateFlow()

    private val lastSection = mutableMapOf(initial.area to initial.section)

    fun open(area: Area) = go(Location(area, lastSection[area] ?: area.sections.first()))

    fun open(area: Area, section: Section) = go(Location(area, section))

    fun select(section: Section) = go(Location(_location.value.area, section))

    private fun go(next: Location) {
        if (next == _location.value) return
        lastSection[next.area] = next.section
        _location.update { next }
        persist(next)
    }
}
