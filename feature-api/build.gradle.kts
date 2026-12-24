plugins {
    id("familiar.android-feature")
}

android {
    namespace = "com.vibeskoding.familiar.app.feature"
    // `assertEveryLookHolds`, for the screen tests of every feature: testImplementation(testFixtures(projects.featureApi))
    testFixtures.enable = true
}

dependencies {
    testFixturesImplementation(projects.sharedCore)
    testFixturesImplementation(projects.uiSystem)
    testFixturesImplementation(platform(libs.compose.bom))
    testFixturesImplementation(libs.compose.foundation)
    testFixturesImplementation(libs.compose.ui.test.junit4)
    // The versions the tests use; the older ones that the line above asks for have no checksum on record.
    testFixturesImplementation(libs.androidx.test.ext.junit)
    testFixturesImplementation(libs.androidx.activity.compose)
    testFixturesImplementation(libs.androidx.lifecycle.runtime.compose)
    testFixturesImplementation(libs.androidx.lifecycle.viewmodel.compose)
    testFixturesImplementation(libs.kotlin.test)
    testImplementation(testFixtures(projects.featureApi))
}
