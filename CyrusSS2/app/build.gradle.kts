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

val fonts = "https://github.com/google/fonts/raw/main/ofl/"
fun download(url: String, path: String) {
    val out = file("src/main/res/$path")
    if (out.exists()) return
    out.parentFile.mkdirs()
    val c = uri(url).toURL().openConnection()
    c.setRequestProperty("User-Agent", "CyrusSS2/1.0")
    val bytes = c.getInputStream().use { it.readBytes() }
    out.writeBytes(bytes)
}
val fetchAssets by tasks.registering {
    doLast {
        download(fonts + "notonastaliqurdu/NotoNastaliqUrdu%5Bwght%5D.ttf", "font/nastaliq.ttf")
        download(fonts + "vazirmatn/Vazirmatn%5Bwght%5D.ttf", "font/vazir.ttf")
        mapOf("tomb" to "Tomb_of_Cyrus", "persepolis" to "Persepolis", "cylinder" to "Cyrus_Cylinder",
              "gate" to "Ishtar_Gate", "sardis" to "Sardis").forEach { (name, page) ->
            val json = uri("https://en.wikipedia.org/w/api.php?action=query&redirects=1&prop=pageimages&piprop=thumbnail&pithumbsize=1600&format=json&titles=$page").toURL().readText()
            val src = Regex("\"source\":\"([^\"]+)\"").find(json)?.groupValues?.get(1) ?: error("No image for $page")
            download(src.replace("\\/", "/"), "drawable-nodpi/$name.jpg")
        }
    }
}
tasks.named("preBuild") { dependsOn(fetchAssets) }
