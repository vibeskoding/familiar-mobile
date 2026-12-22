plugins {
    id("familiar.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.sharedCore)
            api(projects.sharedHost)
        }
    }
}
