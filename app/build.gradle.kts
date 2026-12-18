/*
 * Copyright (c) 2022 NetEase, Inc.  All rights reserved.
 * Use of this source code is governed by a MIT license that can be found in the LICENSE file.
 */

import java.util.Properties

plugins {
    id("com.android.application")
}

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val clinkKey = localProperties.getProperty("clink.key", "")

android {
    compileSdk = 33
    signingConfigs {
        create("release") {
            keyAlias = "changsheng"
            keyPassword = "123456"
            storeFile = file("changsheng.jks")
            storePassword = "123456"
        }
    }
    defaultConfig {
        applicationId = "com.turunsi.lianxun"
        minSdk = 21
        targetSdk = 33
        versionCode = 107
        versionName = "1.0.7"
        buildConfigField("String", "CLINK_KEY", "\"$clinkKey\"")
        multiDexEnabled = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    packagingOptions {
        jniLibs.pickFirsts.add("lib/arm64-v8a/libc++_shared.so")
        jniLibs.pickFirsts.add("lib/armeabi-v7a/libc++_shared.so")
    }
    applicationVariants.all {
        val variant = this
        variant.outputs
            .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
            .forEach { output ->
                val buildType = variant.buildType.name
                val version = variant.versionName

                val outputFileName = "${rootProject.name}_${buildType}_v${version}.apk"
                output.outputFileName = outputFileName
            }
    }
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
    implementation("androidx.appcompat:appcompat:1.4.2")
    implementation("com.google.android.material:material:1.5.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.multidex:multidex:2.0.1")
    //local module code
    implementation(project(":conversationkit-ui"))
    implementation(project(":teamkit-ui"))
    implementation(project(":chatkit-ui"))
    implementation(project(":locationkit"))
    implementation(project(":appbase"))

//    implementation("com.netease.yunxin.kit.contact:contactkit-ui:9.7.0")
//    implementation("com.netease.yunxin.kit.conversation:conversationkit-ui:9.7.0")
//    implementation("com.netease.yunxin.kit.team:teamkit-ui:9.7.0")
//    implementation("com.netease.yunxin.kit.chat:chatkit-ui:9.7.0")
//    implementation("com.netease.yunxin.kit.locationkit:locationkit:9.7.0")
    implementation("com.netease.yunxin.kit.call:call-ui:2.2.0") //呼叫组件 UI 包
    implementation("com.netease.nimlib:avsignalling:10.11.2") //信令组件，与 basesdk 对齐
    configurations.all {
        resolutionStrategy {
            force("com.netease.nimlib:basesdk:10.11.2")
            force("com.netease.nimlib:fusionstorage:10.11.2")
            force("com.netease.nimlib:highavailablenext:10.11.2")
            force("com.netease.nimlib:quic:10.11.2")
            force("com.netease.nimlib:avsignalling:10.11.2")
            force("com.netease.nimlib:chatroom:10.11.2")
            force("com.netease.nimlib:push:10.11.2")
            force("com.netease.nimlib:superteam:10.11.2")
            force("com.netease.nimlib:lucene:10.11.2")
        }
    }
    implementation("com.airbnb.android:lottie:5.0.3")
    implementation("com.github.bumptech.glide:glide:4.13.1")
//    implementation("com.squareup.retrofit2:retrofit:2.9.0")
//    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
//    implementation("com.squareup.retrofit2:converter-scalars:2.9.0")
//    implementation("com.squareup.okhttp3:okhttp:4.9.3")
    implementation("com.huawei.hms:push:6.3.0.302")
    implementation("com.meizu.flyme.internet:push-internal:4.1.0")
    implementation("com.huawei.agconnect:agconnect-core:1.6.5.300")
//    implementation("com.github.jenly1314.AppUpdater:app-updater:1.2.0")
//    implementation("com.github.jenly1314.AppUpdater:app-dialog:1.2.0")
    implementation("com.github.jenly1314.AppUpdater:app-updater:2.1.0")
//app-dialog
    implementation("com.github.jenly1314.AppUpdater:app-dialog:2.1.0")

    implementation("com.google.code.gson:gson:2.9.0")
    implementation("commons-codec:commons-codec:1.10")
    implementation("androidx.annotation:annotation:1.3.0")
    implementation("com.alipay.sdk:alipaysdk-android:+@aar")
}
