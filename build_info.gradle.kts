
extra["appVersionName"] = "2.6.0"
// A floor, not the shipped code: Play picks one above the highest it holds at upload (SG-A-14 section 7).
extra["appVersionCode"] = 252
val buildInfoVersionName = extra["appVersionName"] as String
val buildInfoVersionCode = extra["appVersionCode"] as Int

tasks.register("printAppVersion") {
    group = "build info"
    description = "Prints \"<versionName> <versionCode>\" for CI and manual checks."

    val line = "$buildInfoVersionName $buildInfoVersionCode"
    doLast { println(line) }
}

tasks.register("printChangelogSection") {
    group = "build info"
    description = "Prints the top CHANGELOG block, or the one named by -PchangelogVersion. " +
        "With -PchangelogBase=<file> prints only the lines the top block adds to that file, and fails without one."

    val changelog = rootProject.layout.projectDirectory.file("CHANGELOG").asFile
    val versionName = buildInfoVersionName
    val requestedVersion = providers.gradleProperty("changelogVersion").orNull
    val baseFile = providers.gradleProperty("changelogBase").orNull?.let { rootProject.file(it) }
    // Versions that already have a release tag, comma separated. CI passes them from the tags.
    val released = providers.gradleProperty("changelogReleased").orElse("").get()
        .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    doLast {
        // Local, not script-level: a doLast that calls into the script cannot be stored in the
        // configuration cache.
        data class Block(val versionName: String, val hasVersionCode: Boolean, val lines: List<String>)

        // A block is headed by "Version Name : <x.y.z>". Older blocks also carry a
        // "Version Code : <n>" line above it, which is read past and never written again.
        fun blocksOf(text: List<String>): List<Block> {
            val blocks = mutableListOf<Block>()
            var index = 0
            while (index < text.size) {
                val heading = text[index].trim()
                if (!heading.startsWith("Version Name :")) {
                    index++
                    continue
                }
                val body = text.drop(index + 1).takeWhile {
                    val line = it.trim()
                    !line.startsWith("====") && !line.startsWith("Version Code :") && !line.startsWith("Version Name :")
                }
                blocks += Block(
                    versionName = heading.substringAfter(":").trim(),
                    hasVersionCode = text.getOrNull(index - 1)?.trim()?.startsWith("Version Code :") == true,
                    lines = body.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() },
                )
                index += body.size + 1
            }
            return blocks
        }

        fun partsOf(name: String): List<Int>? =
            name.split(".").map { it.toIntOrNull() ?: return null }.takeIf { it.size == 3 }

        fun isOlder(a: List<Int>, b: List<Int>): Boolean =
            (a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0) < 0

        if (!changelog.isFile) {
            throw GradleException("CHANGELOG not found at ${changelog.absolutePath}.")
        }

        val blocks = blocksOf(changelog.readLines())
        val top = blocks.firstOrNull()
            ?: throw GradleException("CHANGELOG has no \"Version Name : <x.y.z>\" block.")

        val block = if (requestedVersion != null) {
            blocks.firstOrNull { it.versionName == requestedVersion }
                ?: throw GradleException("CHANGELOG has no block for \"Version Name : $requestedVersion\".")
        } else {
            if (top.hasVersionCode) {
                throw GradleException(
                    "The top CHANGELOG block carries a \"Version Code\" line.\n" +
                        "Play picks the versionCode at upload, so a block is headed by \"Version Name : <x.y.z>\" only."
                )
            }
            val topVersion = partsOf(top.versionName)
            val buildVersion = partsOf(versionName)
            if (topVersion == null || buildVersion == null || isOlder(topVersion, buildVersion)) {
                throw GradleException(
                    "The top CHANGELOG block is \"Version Name : ${top.versionName}\", " +
                        "older than appVersionName $versionName in build_info.gradle.kts.\n" +
                        "Start a new block on top for the version being prepared."
                )
            }
            if (top.versionName in released) {
                throw GradleException(
                    "The top CHANGELOG block is \"Version Name : ${top.versionName}\", which is already released.\n" +
                        "Start a new block on top for the next version and write your line there."
                )
            }
            top
        }

        val lines = if (baseFile != null) {
            val baseLines = if (baseFile.isFile) {
                blocksOf(baseFile.readLines())
                    .firstOrNull { it.versionName == block.versionName }
                    ?.lines.orEmpty().toSet()
            } else {
                emptySet()
            }
            val added = block.lines.filter { it.isNotBlank() && it !in baseLines }
            if (added.isEmpty()) {
                throw GradleException(
                    "This pull request adds no line to the top CHANGELOG block.\n" +
                        "Write one line per ticket under \"Version Name : ${block.versionName}\" at the top of CHANGELOG, " +
                        "for example:\n" +
                        "  - SG-112 Return to the exam page instead of retrying when a teacher resets an attempt\n" +
                        "See CONTRIBUTING.md, \"Every PR writes its CHANGELOG line\"."
                )
            }
            added
        } else {
            block.lines
        }

        println(lines.joinToString("\n"))
    }
}
