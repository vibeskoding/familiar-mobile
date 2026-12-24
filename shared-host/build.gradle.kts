plugins {
    id("familiar.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.sharedCore)
        }
        commonTest.dependencies {
            implementation(projects.sharedFakes)
        }
    }
}
