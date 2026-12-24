// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

/** Real multi-OS boot targets, each matching one exact libfwprep.so build. */
enum class BootTarget(
    val id: String,
    val label: String,
    val shortName: String,
    val appleModel: String,
    val gpuBundle: String,
    val daemonAsset: String,
    val minRamMb: Int,
    val isPhoneDisplay: Boolean
) {
    IOS_14("ios_14", "iOS 27.2 · iPhone 14", "iOS", "iPhone14,7",
        "assets/gpu/reims-graphics.bundle", "assets/daemons", 4096, true),
    IPADOS("ipados", "iPadOS 27.2 · iPad mini 6", "iPadOS", "iPad14,1",
        "assets/gpu/reims-graphics.bundle", "assets/daemons", 4096, false),
    WATCHOS("watchos", "watchOS 27.2 · Watch S9", "watchOS", "Watch7,1",
        "assets/gpu-watch/reims-graphics.bundle", "assets/daemons", 2048, false),
    TVOS("tvos", "tvOS 27.3 · Apple TV 4K", "tvOS", "AppleTV14,1",
        "assets/gpu/reims-graphics.bundle", "assets/daemons", 3072, false),
    MACOS("macos", "macOS 27.2 · MacBook Air M1", "macOS", "MacBookAir10,1",
        "assets/gpu-mac/reims-graphics.bundle", "assets/daemons-mac", 8192, false),
    HOMEVIEW("homeview", "HomeView 27.3 · HomePod", "HomeView", "HomeAccessory17,1",
        "assets/gpu/reims-graphics.bundle", "assets/daemons", 2048, false);

    val whitelistSize: Long
        get() = FwprepRunner.SUPPORTED_TARGETS.firstOrNull { it.model == appleModel }?.ipswSizeBytes ?: 0L

    /** Whether a currently imported IPSW can boot this target. */
    fun matchesImage(image: FirmwareImageEntity?): Boolean {
        if (image == null) return true
        if (image.kind != FirmwareKind.IPSW.name) return false
        return FwprepRunner.matchTargetBySize(image.sizeBytes)?.model == appleModel
    }

    /** Whether host hardware can realistically run this target. */
    fun isSupportedByHost(ramMb: Int): Boolean = ramMb >= minRamMb

    companion object {
        fun fromId(id: String?): BootTarget = entries.firstOrNull { it.id == id } ?: IOS_14
    }
}
