plugins {
    id("familiar.android-feature")
}

dependencies {
    implementation(projects.featureApi)
    // The name of the agent in a problem report, which only its adapter writes.
    implementation(projects.adapterClaudecode)
    // Stand-ins until every package is merged; then test code only (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(libs.androidx.work.runtime)
    // The check of every look: widths, large letters, right to left and dark.
    testImplementation(testFixtures(projects.featureApi))
}
