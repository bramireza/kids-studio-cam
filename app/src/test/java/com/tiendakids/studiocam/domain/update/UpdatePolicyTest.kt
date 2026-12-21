package com.tiendakids.studiocam.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    private val validSha = "a".repeat(64)

    @Test
    fun `detects newer version available`() {
        val remote = ReleaseInfo(3, "0.3.0", validSha, 12_000_000L, "/descargar")
        val decision = UpdatePolicy.evaluate(currentVersionCode = 2, remote = remote)
        assertEquals(UpdateDecision.UpdateAvailable(remote), decision)
    }

    @Test
    fun `reports up to date when remote version is equal or older`() {
        val remote = ReleaseInfo(2, "0.2.0", validSha, 12_000_000L, "/descargar")
        val decision = UpdatePolicy.evaluate(currentVersionCode = 2, remote = remote)
        assertEquals(UpdateDecision.UpToDate, decision)
    }

    @Test
    fun `rejects invalid sha256 checksum`() {
        val remote = ReleaseInfo(3, "0.3.0", "not-a-sha", 12_000_000L, "/descargar")
        val decision = UpdatePolicy.evaluate(currentVersionCode = 2, remote = remote)
        assertTrue(decision is UpdateDecision.InvalidMetadata)
    }
}
