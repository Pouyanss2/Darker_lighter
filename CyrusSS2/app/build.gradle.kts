plugins {
    id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.ss2.cyrus"; compileSdk = 34
    defaultConfig { applicationId = "com.ss2.cyrus"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.compose.animation:animation")
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
}

val assets = mapOf(
    "font/nastaliq.ttf" to "https://github.com/google/fonts/raw/main/ofl/notonastaliqurdu/NotoNastaliqUrdu%5Bwght%5D.ttf",
    "drawable-nodpi/tomb.jpg" to "https://commons.wikimedia.org/wiki/Special:FilePath/Cyrus_the_Great_Tomb%2C_Pasargadae.jpg?width=1280",
    "drawable-nodpi/persepolis.jpg" to "https://commons.wikimedia.org/wiki/Special:FilePath/Persepolis%2C_Iran%281%29.jpg?width=1280",
)
val fetchAssets by tasks.registering {
    doLast {
        assets.forEach { (path, url) ->
            val out = file("src/main/res/$path")
            if (!out.exists()) {
                out.parentFile.mkdirs()
                val c = uri(url).toURL().openConnection()
                c.setRequestProperty("User-Agent", "CyrusSS2/1.0")
                val tmp = file("${layout.buildDirectory.get()}/${out.name}")
                tmp.parentFile.mkdirs()
                c.getInputStream().use { i -> tmp.outputStream().use { i.copyTo(it) } }
                tmp.copyTo(out, overwrite = true)
            }
        }
    }
}
tasks.named("preBuild") { dependsOn(fetchAssets) }
