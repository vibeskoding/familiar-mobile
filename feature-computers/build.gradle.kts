plugins {
    id("familiar.android-feature")
}

dependencies {
    implementation(projects.featureApi)
    // Stand-ins until every package is merged; then test code only (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(projects.adapterClaudecode)
    implementation(libs.sshj)
    implementation(libs.bouncycastle.provider)
    // An SSH server for tests on the JVM only.
    testImplementation(libs.mina.sshd.core)
}
