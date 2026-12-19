package com.wattsup.app.domain

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkArchitectureTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun apkWithLibs(name: String, abis: List<String>): File {
        val file = temp.newFile(name)
        ZipOutputStream(file.outputStream()).use { zip ->
            abis.forEach { abi ->
                zip.putNextEntry(ZipEntry("lib/$abi/libface_detector_v2_jni.so"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }
        return file
    }

    @Test
    fun unifiedApkWithEveryAbiIsCompatibleWithArmAndX86Devices() {
        val apk = apkWithLibs("unified.apk", listOf("x86", "x86_64", "armeabi-v7a", "arm64-v8a"))
        val report = ApkArchitecture.inspect(apk.absolutePath, listOf("arm64-v8a", "armeabi-v7a"))
        assertTrue(report.compatible)
        assertTrue(report.hasNativeLibraries)
        assertEquals(listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64"), report.apkAbis)

        val x86Report = ApkArchitecture.inspect(apk.absolutePath, listOf("x86_64"))
        assertTrue(x86Report.compatible)
    }

    @Test
    fun singleAbiApkRejectsDevicesWithOnlyOtherArchitectures() {
        val apk = apkWithLibs("arm64.apk", listOf("arm64-v8a"))

        val bit64Phone = ApkArchitecture.inspect(apk.absolutePath, listOf("arm64-v8a", "armeabi-v7a"))
        assertTrue(bit64Phone.compatible)

        val bit32Phone = ApkArchitecture.inspect(apk.absolutePath, listOf("armeabi-v7a", "armeabi"))
        assertFalse(bit32Phone.compatible)
        assertEquals(listOf("arm64-v8a"), bit32Phone.apkAbis)
    }

    @Test
    fun apkWithoutNativeLibrariesIsCompatibleEverywhere() {
        val apk = temp.newFile("no-libs.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }
        val report = ApkArchitecture.inspect(apk.absolutePath, listOf("armeabi-v7a"))
        assertTrue(report.compatible)
        assertFalse(report.hasNativeLibraries)
    }

    @Test
    fun unreadableSourceFailsOpenInsteadOfBlockingStartup() {
        val missing = ApkArchitecture.inspect(temp.root.resolve("missing.apk").absolutePath, listOf("arm64-v8a"))
        assertTrue(missing.compatible)
        assertTrue(missing.apkAbis.isEmpty())

        val notZip = temp.newFile("garbage.apk").apply { writeText("not a zip") }
        val garbage = ApkArchitecture.inspect(notZip.absolutePath, listOf("arm64-v8a"))
        assertTrue(garbage.compatible)
        assertTrue(garbage.apkAbis.isEmpty())
    }

    @Test
    fun unknownDeviceAbiListFailsOpen() {
        val apk = apkWithLibs("arm64.apk", listOf("arm64-v8a"))
        assertTrue(ApkArchitecture.inspect(apk.absolutePath, emptyList()).compatible)
    }
}
