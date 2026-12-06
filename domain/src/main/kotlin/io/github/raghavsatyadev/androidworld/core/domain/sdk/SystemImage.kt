package io.github.raghavsatyadev.androidworld.core.domain.sdk

/** One row of `android sdk list`. [path] uses slashes, e.g. `system-images/android-34/google_apis/x86_64`. */
data class SdkPackage(
    val path: String,
    val version: String, // "7.0.0", "2.0.0 (+1)" kept whole, "30.0.15729638-rc.2", "unknown"
    val description: String,
    val channel: String? = null, // "beta" / "canary" / "dev" when the row shows one
    val update: String? = null, // the version after "->" when the row shows one
)

/** Installed and available packages, as the two sections of the listing. */
data class SdkListing(val installed: List<SdkPackage>, val available: List<SdkPackage>)

/** Google services tier included in a [SystemImage]. */
enum class SystemImageServices(val label: String) {
    PlayStore("Google Play Store"),
    PlayServices("Play Services"),
    None("None (AOSP)"),
}

/**
 * An emulator system image. [apiLevel] is the text after `android-` without any extension suffix
 * ("34", "37.2", "38.0-beta1", "Baklava", "CANARY", "canary-20261104"); [extension] is N from `-extN`, else null.
 */
data class SystemImage(
    val path: String,
    val apiLevel: String,
    val extension: Int?,
    val tag: String, // "google_apis", "google_apis_playstore", "default", "android-tv", ...
    val abi: String, // "x86_64", "arm64-v8a", ...
    val version: String,
    val description: String,
    val installed: Boolean,
) {
    /** The id avdmanager and sdkmanager take: path with ';' instead of '/'. */
    val packageId: String get() = path.replace('/', ';')

    /** "API 34", "API 34 ext 10", "API 38.0-beta1", "API Baklava". */
    val apiLabel: String
        get() = if (extension != null) "API $apiLevel ext $extension" else "API $apiLevel"

    /** Whether this image uses 16 KB memory pages (`_ps16k` or `-ps16k` suffix). */
    val is16KbPages: Boolean
        get() = tag.endsWith("_ps16k", ignoreCase = true) || tag.endsWith("-ps16k", ignoreCase = true)

    /** Whether this image includes Google Play Store, Play Services (Google APIs), or neither (AOSP). */
    val services: SystemImageServices
        get() = when {
            tag.contains("playstore", ignoreCase = true) -> SystemImageServices.PlayStore
            tag.startsWith("google_", ignoreCase = true) || tag.startsWith("google-", ignoreCase = true) ->
                SystemImageServices.PlayServices
            else -> SystemImageServices.None
        }

    /** Human-readable Android OS version, e.g. "Android 18 Beta 1", "Android 16.1", "Android 14", "Android Canary". */
    val osVersionLabel: String
        get() = SystemImages.osVersionLabel(apiLevel)

    /** Form factor / target label (Phone/Tablet, Wear OS, Google TV, Android TV, Automotive, Desktop, XR, ATD). */
    val targetLabel: String
        get() {
            val baseTag = tag.removeSuffix("_ps16k").removeSuffix("-ps16k")
            return when {
                baseTag.startsWith("android-wear") -> "Wear OS"
                baseTag == "google-tv" -> "Google TV"
                baseTag == "android-tv" -> "Android TV"
                baseTag.startsWith("android-automotive") -> "Automotive"
                baseTag == "android-desktop" -> "Desktop"
                baseTag.contains("xr") || baseTag == "ai-glasses" -> "XR"
                baseTag.endsWith("_atd") -> "ATD"
                baseTag.endsWith("_tablet") -> "Tablet"
                else -> "Phone / Tablet"
            }
        }

    /**
     * Human tag: google_apis -> "Google APIs", google_apis_playstore -> "Google Play", default -> "AOSP",
     * google_atd -> "Google APIs ATD", aosp_atd -> "AOSP ATD", android-tv -> "Android TV", google-tv -> "Google TV",
     * android-wear -> "Wear OS", android-automotive -> "Automotive", android-automotive-playstore -> "Automotive with Google Play",
     * android-desktop -> "Desktop"; a "_ps16k" or "-ps16k" suffix adds " (16 KB pages)"; anything else: replace '_' and '-' with spaces
     * and capitalise each word.
     */
    val tagLabel: String
        get() {
            val hasPs16k = is16KbPages
            val baseTag = tag.removeSuffix("_ps16k").removeSuffix("-ps16k")
            val baseLabel = when (baseTag) {
                "google_apis" -> "Google APIs"
                "google_apis_playstore" -> "Google Play"
                "default" -> "AOSP"
                "google_atd" -> "Google APIs ATD"
                "aosp_atd" -> "AOSP ATD"
                "android-tv" -> "Android TV"
                "google-tv" -> "Google TV"
                "android-wear" -> "Wear OS"
                "android-automotive" -> "Automotive"
                "android-automotive-playstore" -> "Automotive with Google Play"
                "android-desktop" -> "Desktop"
                else -> baseTag
                    .split('_', '-')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { word ->
                        word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    }
            }
            return if (hasPs16k) "$baseLabel (16 KB pages)".trim() else baseLabel
        }
}

/** Pure-Kotlin utilities for parsing, merging, and ordering emulator [SystemImage] entries. */
object SystemImages {
    private val pathRegex =
        Regex("""^system-images/android-([^/]+?)(?:-ext(\d+))?/([^/]+)/([^/]+)$""")

    private val numericApiRegex = Regex("""^(\d+(?:\.\d+)*)(?:-(.+))?$""")
    private val prereleaseNumRegex = Regex("""^([A-Za-z]+)(\d+)$""")

    /** Parses an [SdkPackage] into a [SystemImage], or null if the path is not a system image. */
    fun from(pkg: SdkPackage, installed: Boolean): SystemImage? {
        val match = pathRegex.matchEntire(pkg.path) ?: return null
        val apiLevel = match.groupValues[1]
        val extension = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
        val tag = match.groupValues[3]
        val abi = match.groupValues[4]
        return SystemImage(
            path = pkg.path,
            apiLevel = apiLevel,
            extension = extension,
            tag = tag,
            abi = abi,
            version = pkg.version,
            description = pkg.description,
            installed = installed,
        )
    }

    /** Human-readable Android OS version for an [apiLevel] like "38.0-beta1", "36.1", "34", "CANARY". */
    fun osVersionLabel(apiLevel: String): String {
        val match = numericApiRegex.matchEntire(apiLevel)
        if (match == null) {
            return when {
                apiLevel.equals("CANARY", ignoreCase = true) -> "Android Canary"
                apiLevel.startsWith("canary-", ignoreCase = true) -> "Android Canary (${apiLevel.substringAfter('-')})"
                else -> "Android $apiLevel"
            }
        }
        val parts = match.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
        val major = parts.firstOrNull() ?: return "API $apiLevel"
        val minor = parts.getOrNull(1)?.takeIf { it > 0 }
        val baseOs = when (major) {
            10 -> "2.3.3"
            14 -> "4.0"
            15 -> "4.0.3"
            16 -> "4.1"
            17 -> "4.2"
            18 -> "4.3"
            19 -> "4.4"
            21 -> "5.0"
            22 -> "5.1"
            23 -> "6.0"
            24 -> "7.0"
            25 -> "7.1"
            26 -> "8.0"
            27 -> "8.1"
            28 -> "9"
            29 -> "10"
            30 -> "11"
            31 -> "12"
            32 -> "12L"
            else -> if (major >= 33) (major - 20).toString() else "API $major"
        }
        val versionWithMinor = if (minor != null && major >= 33) "$baseOs.$minor" else baseOs
        val suffix = match.groupValues[2].takeIf { it.isNotEmpty() }?.let(::formatPrerelease)
        return buildString {
            append("Android ")
            append(versionWithMinor)
            if (suffix != null) {
                append(' ')
                append(suffix)
            }
        }
    }

    private fun formatPrerelease(raw: String): String {
        val numMatch = prereleaseNumRegex.matchEntire(raw)
        if (numMatch != null) {
            val word = numMatch.groupValues[1].replaceFirstChar { it.titlecase() }
            return "$word ${numMatch.groupValues[2]}"
        }
        return raw.replace('-', ' ').replaceFirstChar { it.titlecase() }
    }

    /**
     * Orders API levels ascending: numeric levels compare by parts ("38.0-beta1" > "37.2" > "37.2-beta3" > "37" > "36.1" > "9"),
     * stable releases sort above prereleases of the same numeric API, non-numeric codenames sort above every number,
     * and codenames compare alphabetically.
     */
    val apiOrder: Comparator<String> = Comparator { a, b ->
        val aMatch = numericApiRegex.matchEntire(a)
        val bMatch = numericApiRegex.matchEntire(b)
        when {
            aMatch == null && bMatch == null -> a.compareTo(b, ignoreCase = true).let { if (it != 0) it else a.compareTo(b) }
            aMatch == null && bMatch != null -> 1
            aMatch != null && bMatch == null -> -1
            else -> {
                val numCmp = compareNumericParts(aMatch!!.groupValues[1], bMatch!!.groupValues[1])
                if (numCmp != 0) return@Comparator numCmp
                val aPre = aMatch.groupValues[2]
                val bPre = bMatch.groupValues[2]
                when {
                    aPre.isEmpty() && bPre.isEmpty() -> 0
                    aPre.isEmpty() -> 1
                    bPre.isEmpty() -> -1
                    else -> comparePrerelease(aPre, bPre)
                }
            }
        }
    }

    /**
     * Merges installed and available system images, deduping by path with installed entries winning.
     * Sorted by API newest first, extension (null first), tag, then ABI.
     */
    fun merge(listing: SdkListing): List<SystemImage> {
        val byPath = LinkedHashMap<String, SystemImage>()
        for (pkg in listing.available) {
            from(pkg, installed = false)?.let { byPath[it.path] = it }
        }
        for (pkg in listing.installed) {
            from(pkg, installed = true)?.let { byPath[it.path] = it }
        }
        return byPath.values.sortedWith(
            compareByDescending<SystemImage, String>(apiOrder) { it.apiLevel }
                .thenBy(nullsFirst<Int>()) { it.extension }
                .thenBy { it.tag }
                .thenBy { it.abi }
        )
    }

    /** Supported emulator ABIs for host architecture [osArch]. Returns empty set when architecture is unknown. */
    fun hostAbis(osArch: String): Set<String> =
        when (osArch.lowercase()) {
            "amd64", "x86_64" -> setOf("x86_64", "x86")
            "aarch64", "arm64" -> setOf("arm64-v8a")
            else -> emptySet()
        }

    private fun compareNumericParts(a: String, b: String): Int {
        val aParts = a.split('.').mapNotNull { it.toIntOrNull() }
        val bParts = b.split('.').mapNotNull { it.toIntOrNull() }
        val maxParts = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxParts) {
            val aPart = aParts.getOrElse(i) { 0 }
            val bPart = bParts.getOrElse(i) { 0 }
            val diff = aPart.compareTo(bPart)
            if (diff != 0) return diff
        }
        return aParts.size.compareTo(bParts.size)
    }

    private fun comparePrerelease(a: String, b: String): Int {
        val aNum = prereleaseNumRegex.matchEntire(a)
        val bNum = prereleaseNumRegex.matchEntire(b)
        if (aNum != null && bNum != null && aNum.groupValues[1].equals(bNum.groupValues[1], ignoreCase = true)) {
            return aNum.groupValues[2].toInt().compareTo(bNum.groupValues[2].toInt())
        }
        return a.compareTo(b, ignoreCase = true)
    }
}
