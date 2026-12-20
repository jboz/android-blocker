package com.banan4.androidblocker

import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal data class GitHubRelease(val versionCode: Long) {
    val versionName: String get() = "1.0.$versionCode"
    val downloadUrl: String
        get() = "https://github.com/$REPO/releases/download/v$versionName/android-blocker-$versionName.apk"

    companion object {
        private const val REPO = "jboz/android-blocker"
        private val tagPattern = Regex("""v1\.0\.([1-9][0-9]*)""")

        fun fetch(installedVersion: Long): GitHubRelease? {
            val connection = URL("https://api.github.com/repos/$REPO/releases/latest")
                .openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                val status = connection.responseCode
                if (status != HttpsURLConnection.HTTP_OK) {
                    throw IOException("GitHub returned HTTP $status")
                }
                return connection.inputStream.bufferedReader().use {
                    parse(JSONObject(it.readText()), installedVersion)
                }
            } finally {
                connection.disconnect()
            }
        }

        fun parse(response: JSONObject, installedVersion: Long): GitHubRelease? {
            if (response.getBoolean("draft") || response.getBoolean("prerelease")) {
                throw IOException("Expected a stable GitHub release")
            }
            val versionCode = tagPattern.matchEntire(response.getString("tag_name"))
                ?.groupValues?.get(1)?.toIntOrNull()?.toLong()
                ?: throw IOException("Unexpected GitHub release tag")
            if (versionCode <= installedVersion) return null

            val release = GitHubRelease(versionCode)
            val assets = response.getJSONArray("assets")
            val expectedName = "android-blocker-${release.versionName}.apk"
            if ((0 until assets.length()).none {
                    assets.getJSONObject(it).optString("name") == expectedName
                }
            ) {
                throw IOException("Expected APK is missing from the GitHub release")
            }
            return release
        }
    }
}
