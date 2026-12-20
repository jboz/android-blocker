package com.banan4.androidblocker

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class GitHubReleaseTest {
    @Test
    fun newerStableReleaseOffersDirectApkDownload() {
        val response = release("v1.0.10", "android-blocker-1.0.10.apk")
        assertEquals(
            "https://github.com/jboz/android-blocker/releases/download/v1.0.10/android-blocker-1.0.10.apk",
            GitHubRelease.parse(response, installedVersion = 9)?.downloadUrl,
        )
    }

    @Test
    fun installedOrOlderReleaseDoesNotOfferDownload() {
        val response = release("v1.0.3")
        assertNull(GitHubRelease.parse(response, installedVersion = 3))
        assertNull(GitHubRelease.parse(response, installedVersion = 4))
    }

    @Test
    fun newerReleaseWithoutTheExactApkFails() {
        for (response in listOf(release("v1.0.4"), release("v1.0.4", "android-blocker-1.0.3.apk"))) {
            assertThrows(IOException::class.java) {
                GitHubRelease.parse(response, installedVersion = 3)
            }
        }
    }

    @Test
    fun rejectsUnexpectedTagsAndUnstableReleases() {
        for (response in listOf(
            release("v1.0.4-rc1"),
            release("v1.0.2147483648"),
            release("v1.0.4", "android-blocker-1.0.4.apk").put("prerelease", true),
            release("v1.0.4", "android-blocker-1.0.4.apk").put("draft", true),
        )) {
            assertThrows(IOException::class.java) {
                GitHubRelease.parse(response, installedVersion = 3)
            }
        }
    }

    private fun release(tag: String, vararg assets: String): JSONObject = JSONObject()
        .put("draft", false)
        .put("prerelease", false)
        .put("tag_name", tag)
        .put("assets", JSONArray().apply {
            for (asset in assets) {
                put(JSONObject().put("name", asset).put("browser_download_url", "https://example.com/file"))
            }
        })
}
