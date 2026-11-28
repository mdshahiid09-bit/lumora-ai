package com.flexiblesoftware.lumoraai.core.update

/**
 * Centralized GitHub Release update configuration.
 * Replace GITHUB_OWNER and GITHUB_REPO with your real repository before publishing public releases.
 * Never embed a GitHub Personal Access Token (PAT) inside the APK.
 */
object UpdateConfig {
    const val GITHUB_OWNER: String = "mdshahiid09-bit"
    const val GITHUB_REPO: String = "lumora-ai"
    const val EXPECTED_APPLICATION_ID: String = "com.flexiblesoftware.lumoraai"
    const val MANIFEST_ASSET_NAME: String = "update-manifest.json"
    const val APK_ASSET_PREFIX: String = "LumoraAI-v"
    const val APK_ASSET_SUFFIX: String = ".apk"
    const val FOREGROUND_CHECK_COOLDOWN_MS: Long = 15 * 60 * 1000L // 15 minutes

    fun latestReleaseApiUrl(owner: String = GITHUB_OWNER, repo: String = GITHUB_REPO): String =
        "https://api.github.com/repos/$owner/$repo/releases/latest"

    fun isConfigured(owner: String = GITHUB_OWNER, repo: String = GITHUB_REPO): Boolean =
        owner.isNotBlank() && repo.isNotBlank() &&
            !owner.startsWith("YOUR_") && !repo.startsWith("YOUR_")
}
