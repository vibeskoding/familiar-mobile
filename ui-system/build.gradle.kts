plugins {
    id("familiar.android-library")
}

android {
    namespace = "com.vibeskoding.familiar.ui.system"
}

dependencies {
    api(projects.sharedCore)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(platform(libs.junit.bom))
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
