// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Ziad Khaled

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "SahihHadith"
include(":app")
