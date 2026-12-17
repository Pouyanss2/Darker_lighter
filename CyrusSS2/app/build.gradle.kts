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

        val names = listOf("tomb", "persepolis", "cylinder", "gate", "sardis")
        names.forEach { name ->
            val folder = file("src/main/res/drawable-nodpi")
            val jpg = file("$folder/$name.jpg")
            val xml = file("$folder/$name.xml")

            if (!jpg.exists() && !xml.exists()) {
                folder.mkdirs()
                xml.writeText("""
                    <vector xmlns:android="http://schemas.android.com/apk/res/android"
                        android:width="512dp"
                        android:height="320dp"
                        android:viewportWidth="512"
                        android:viewportHeight="320">
                        <path android:fillColor="#202B35"
                            android:pathData="M0,0h512v320h-512z"/>
                        <path android:fillColor="#B99A5B"
                            android:pathData="M0,260 L100,210 L180,250 L260,170 L350,240 L430,190 L512,240 V320 H0 Z"/>
                        <path android:fillColor="#D6BC83"
                            android:pathData="M190,250 V145 H220 V250 Z M285,250 V145 H315 V250 Z M175,145 H330 V165 H175 Z M160,130 H345 V145 H160 Z"/>
                    </vector>
                """.trimIndent())
            }
        }

    }
}
tasks.named("preBuild") { dependsOn(fetchAssets) }
