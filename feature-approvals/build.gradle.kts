plugins {
    id("familiar.android-feature")
}

// What the app installs on a computer is part of the app: the reviewed files of host-package/bundle, unchanged.
val hookBundle = rootProject.layout.projectDirectory.dir("host-package/bundle")

android {
    sourceSets.getByName("main").assets.directories.add(hookBundle.asFile.path)
}

dependencies {
    implementation(projects.featureApi)
    // Stand-ins until every package is merged; then test code only (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(projects.adapterClaudecode)
    implementation(projects.uiRender)
}

// The signed answers are tested against the real hook, which runs in a scratch folder of this module's build folder.
tasks.withType<Test>().configureEach {
    inputs.dir(hookBundle).withPropertyName("hookBundle").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("familiar.hook.bundle", hookBundle.asFile.path)
}
