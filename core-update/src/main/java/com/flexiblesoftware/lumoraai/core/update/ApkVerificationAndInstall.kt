package com.flexiblesoftware.lumoraai.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.ErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

object Sha256Verifier {
    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun matches(file: File, expectedHex: String): Boolean =
        computeSha256(file).equals(expectedHex.trim(), ignoreCase = true)
}

@Singleton
class ApkIntegrityValidator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Validates:
     * 1. SHA-256 checksum matches the release manifest.
     * 2. APK packageName matches com.flexiblesoftware.lumoraai.
     * 3. APK versionCode is strictly greater than currently installed versionCode.
     * 4. APK signing certificate matches the currently installed application's certificate.
     */
    fun validateApk(
        apkFile: File,
        expectedSha256: String,
        currentVersionCode: Int,
        expectedPackageName: String = UpdateConfig.EXPECTED_APPLICATION_ID,
    ): AppResult<Unit> {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return AppResult.Error("Downloaded APK file is missing or empty.", code = ErrorCode.INVALID_INPUT)
        }
        if (!Sha256Verifier.matches(apkFile, expectedSha256)) {
            return AppResult.Error(
                message = "SHA-256 checksum mismatch. The downloaded APK may be corrupted or tampered with.",
                code = ErrorCode.CHECKSUM_MISMATCH,
            )
        }

        val pm = context.packageManager
        val archiveInfo = getPackageArchiveInfoCompat(pm, apkFile.absolutePath)
            ?: return AppResult.Error("Downloaded file is not a valid Android APK.", code = ErrorCode.INVALID_INPUT)

        if (archiveInfo.packageName != expectedPackageName) {
            return AppResult.Error(
                message = "Package identity mismatch: expected '$expectedPackageName', found '${archiveInfo.packageName}'.",
                code = ErrorCode.PACKAGE_MISMATCH,
            )
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode
        }
        if (archiveVersionCode <= currentVersionCode) {
            return AppResult.Error(
                message = "Downloaded APK version ($archiveVersionCode) is not newer than installed version ($currentVersionCode).",
                code = ErrorCode.INVALID_INPUT,
            )
        }

        val installedInfo = getInstalledPackageInfoCompat(pm, expectedPackageName)
        if (installedInfo != null) {
            val installedCerts = extractCertDigests(installedInfo)
            val archiveCerts = extractCertDigests(archiveInfo)
            if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty() && installedCerts != archiveCerts) {
                return AppResult.Error(
                    message = "Signing certificate mismatch. This APK was signed with a different key and cannot update the installed app.",
                    code = ErrorCode.SIGNATURE_MISMATCH,
                )
            }
        }
        return AppResult.Success(Unit)
    }

    @Suppress("DEPRECATION")
    private fun getPackageArchiveInfoCompat(pm: PackageManager, path: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return pm.getPackageArchiveInfo(path, flags)
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfoCompat(pm: PackageManager, pkg: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return runCatching { pm.getPackageInfo(pkg, flags) }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractCertDigests(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptySet()

        return sigs.map { sig ->
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}

@Singleton
class ApkInstallerLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true

    fun createUnknownSourcesPermissionIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Launches Android's standard system package installer via FileProvider content URI.
     * Standard Android apps on consumer devices cannot silently self-install; the user must confirm.
     */
    fun createInstallIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
