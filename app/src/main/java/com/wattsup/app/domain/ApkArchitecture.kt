package com.wattsup.app.domain

import java.util.zip.ZipFile

/**
 * Result of comparing the CPU architectures packaged inside the installed APK with the ABIs the
 * device can run. [apkAbis] is empty when the APK contains no native libraries at all, which is
 * compatible with every device.
 */
data class ArchitectureReport(
    val deviceAbis: List<String>,
    val apkAbis: List<String>,
) {
    val compatible: Boolean
        get() = deviceAbis.isEmpty() ||
            apkAbis.isEmpty() ||
            apkAbis.any { abi -> deviceAbis.any { it == abi } }

    val hasNativeLibraries: Boolean
        get() = apkAbis.isNotEmpty()
}

/**
 * Lightweight install diagnostics: a unified APK carries every ABI, while a future split or
 * single-ABI sideload only carries the architectures it was built for. Android Package Manager
 * normally rejects a mismatched install before any app code runs; this check is a defensive
 * in-app fallback that can show a helpful screen instead of failing later on a native call.
 */
object ApkArchitecture {
    fun inspect(sourceDir: String?, deviceAbis: List<String>): ArchitectureReport {
        val device = deviceAbis.map { it.trim() }.filter { it.isNotEmpty() }
        val apkAbis = if (sourceDir.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                ZipFile(sourceDir).use { zip ->
                    zip.entries().asSequence()
                        .mapNotNull { entry ->
                            val parts = entry.name.split('/')
                            if (parts.size >= 3 && parts[0] == "lib" && parts[1].isNotBlank()) {
                                parts[1]
                            } else {
                                null
                            }
                        }
                        .toSortedSet()
                        .toList()
                }
            }.getOrDefault(emptyList())
        }
        return ArchitectureReport(deviceAbis = device, apkAbis = apkAbis)
    }
}
