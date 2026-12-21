package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderCatalogRulesTest {

    private fun fakeProject(id: String, folderId: String?): SavedPhotoProject = SavedPhotoProject(
        id = id,
        createdAtMillis = 1L,
        metadata = PhotoMetadata(),
        renderedPath = "/tmp/$id.jpg",
        cutoutPath = "/tmp/$id.png",
        folderId = folderId,
    )

    @Test
    fun `sanitizes folder names and detects case-insensitive duplicates`() {
        assertEquals("Navidad 2026", FolderCatalogRules.sanitizeName("  Navidad   2026  "))
        assertEquals(28, FolderCatalogRules.sanitizeName("A".repeat(40)).length)

        val existing = listOf(PhotoFolder("f1", "Navidad", 1L), PhotoFolder("f2", "Verano", 2L))
        assertTrue(FolderCatalogRules.isDuplicateName("  navidad ", existing))
        assertFalse(FolderCatalogRules.isDuplicateName("Navidad", existing, ignoreFolderId = "f1"))
        assertFalse(FolderCatalogRules.isDuplicateName("Ofertas", existing))
    }

    @Test
    fun `filters and counts projects across All, Unfiled, and Specific folders`() {
        val projects = listOf(
            fakeProject("p1", null),
            fakeProject("p2", "f1"),
            fakeProject("p3", "f1"),
            fakeProject("p4", "f2"),
        )

        assertEquals(4, FolderCatalogRules.filterProjects(projects, FolderFilter.All).size)
        assertEquals(listOf("p1"), FolderCatalogRules.filterProjects(projects, FolderFilter.Unfiled).map { it.id })
        assertEquals(listOf("p2", "p3"), FolderCatalogRules.filterProjects(projects, FolderFilter.Specific("f1")).map { it.id })

        val counts = FolderCatalogRules.countByFolder(projects)
        assertEquals(1, counts[null])
        assertEquals(2, counts["f1"])
        assertEquals(1, counts["f2"])
    }
}
