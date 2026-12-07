plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.room)
}

fun gitOutput(vararg args: String): String? = try {
    val output = providers.exec {
        workingDir(rootDir)
        commandLine("git", "--no-optional-locks", *args)
        isIgnoreExitValue = true
    }

    if (output.result.get().exitValue == 0) {
        output.standardOutput.asText.get().trim()
    } else {
        null
    }
} catch (_: GradleException) {
    null
}

val releaseTagPattern = Regex("""v[0-9]+\.[0-9]+\.[0-9]+""")
val gitTags = gitOutput(
    "tag", "--points-at", "HEAD", "--sort=-version:refname"
)
val releaseTag = gitTags
    ?.lineSequence()
    ?.firstOrNull { releaseTagPattern.matches(it) }

// Pass -PrequireReleaseTag=true when building artifacts for publication.
val gitStatus = gitOutput(
    "status", "--porcelain", "--untracked-files=normal"
)
val requireReleaseTag =
    providers.gradleProperty("requireReleaseTag").orNull == "true"
if (requireReleaseTag) {
    require(gitTags != null) {
        "Failed to retrieve Git tags."
    }
    require(releaseTag != null) {
        "Publication requires a vMAJOR.MINOR.PATCH Git tag on HEAD. Ensure tags are fetched."
    }
    require(gitStatus != null) {
        "Publication requires a verifiable Git working tree."
    }
    require(gitStatus.isEmpty()) {
        "Publication requires a clean Git working tree."
    }
}

val baseVersionName = releaseTag?.removePrefix("v") ?: "0.0.0-dev"

val dirtyVersionSuffix = when {
    gitStatus == null -> "+unknown"
    gitStatus.isEmpty() -> ""
    else -> {
        val commit = gitOutput("rev-parse", "--short", "HEAD")
        if (commit.isNullOrEmpty()) "+dirty" else "+$commit.dirty"
    }
}

val gitVersionCode = if (releaseTag == null) {
    1
} else {
    val (major, minor, patch) = baseVersionName.split(".").map { component ->
        val value = component.toIntOrNull()
        require(value != null && component == value.toString()) {
            "Invalid version component '$component' in Git tag '$releaseTag'. Use integers without leading zeros."
        }
        value
    }
    require(minor in 0..99 && patch in 0..99) {
        "Minor and patch versions in Git tag '$releaseTag' must be between 0 and 99."
    }

    val code = major.toLong() * 10_000 + minor * 100 + patch
    require(code in 2..2_100_000_000) {
        "Version code $code from Git tag '$releaseTag' must be between 2 and 2100000000. " +
                "Version code 1 is reserved for untagged builds."
    }
    code.toInt()
}

android {
    namespace = "net.mehrzad.protosms"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "net.mehrzad.protosms"
        minSdk = 30
        targetSdk = 37
        versionCode = gitVersionCode
        versionName = baseVersionName + dirtyVersionSuffix
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        viewBinding = true
        aidl = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
    generateKotlin = false
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.recyclerview)
    implementation(libs.cardview)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    compileOnly(libs.xposed)
}