plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "com.goreecloud.viewer"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { applicationId = "com.goreecloud.viewer"; minSdk = 26; targetSdk = 36; versionCode = 18; versionName = "0.1.0-alpha.18"; testInstrumentationRunner = "com.goreecloud.viewer.PdfSmokeInstrumentation" }
    buildFeatures { compose = true }
    // Built by engines/goreemark/build.sh. Without it the app builds and reports GoreeMark as unavailable.
    sourceSets["main"].jniLibs.directories.add(rootProject.file("../../engines/goreemark/out/jniLibs").path)
    testOptions.unitTests.all {
        val engine = rootProject.file("../../engines/goreemark/out/host")
        it.systemProperty("java.library.path", engine.path)
        it.systemProperty("viewer.engine", engine.resolve("libviewer_goreemark.so").path)
        it.inputs.files(engine.resolve("libviewer_goreemark.so")).withPropertyName("viewerEngine")
        it.systemProperty("viewer.fixtures", file("src/androidTest/assets").path)
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":gc-ui-compose"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.material3:material3:1.5.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517") // JVM stand-in for the Android platform parser
}
