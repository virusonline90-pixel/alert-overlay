plugins {
    base
}

repositories {
    google()
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}

val deps by configurations.creating

dependencies {
    deps("androidx.core:core-ktx:1.13.1")
    deps("androidx.appcompat:appcompat:1.7.0")
    deps("com.google.android.material:material:1.12.0")
    deps("androidx.constraintlayout:constraintlayout:2.1.4")
    deps("androidx.fragment:fragment-ktx:1.8.5")
    deps("androidx.recyclerview:recyclerview:1.3.2")
    deps("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    deps("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    deps("androidx.datastore:datastore-preferences:1.1.1")
    deps("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    deps("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
    deps("com.github.pedroSG94.RootEncoder:library:2.5.4-1.8.22")
    deps("androidx.datastore:datastore-preferences-android:1.1.1@aar")
    deps("androidx.datastore:datastore-core-android:1.1.1@aar")
    deps("androidx.datastore:datastore-android:1.1.1@aar")
    deps("androidx.lifecycle:lifecycle-viewmodel-android:2.8.7@aar")
    deps("androidx.lifecycle:lifecycle-runtime-android:2.8.7@aar")
    deps("androidx.lifecycle:lifecycle-runtime-ktx-android:2.8.7@aar")
}

tasks.register<Copy>("copyDeps") {
    from(deps)
    into(layout.projectDirectory.dir("out"))
}
