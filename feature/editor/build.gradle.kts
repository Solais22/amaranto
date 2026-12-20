plugins {
    id("amaranto.android.feature")
}

android {
    namespace = "com.amaranto.feature.editor"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(project(":core:layout"))
    implementation(project(":core:docx"))
    implementation(libs.androidx.activity.compose)
}
