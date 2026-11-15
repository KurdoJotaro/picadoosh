package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UserCategoryContractTest {
    @Test
    fun turkishDottedCapitalNameNormalizesToTheSameIdentity() {
        assertEquals(normalizeCategoryName("Kediler"), normalizeCategoryName("KEDİLER"))
    }

    @Test
    fun categoryNamesAreCanonicalAndUserOwned() {
        assertEquals("üniversite tahtaları", normalizeCategoryName("  Üniversite   Tahtaları "))
        val category = category("Üniversite Tahtaları")
        assertEquals("üniversite tahtaları", category.normalizedName)
    }

    @Test
    fun snapshotRejectsDecisionForMissingCategory() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            UserCategorySnapshot(
                categories = emptyList(),
                decisions = listOf(decision(CategoryDecisionKind.ACCEPTED_LABEL)),
            )
        }
        assertEquals("Category decision references a missing category", failure.message)
    }

    @Test
    fun semanticDecisionRejectsUnsupportedVideo() {
        assertThrows(IllegalArgumentException::class.java) {
            decision(CategoryDecisionKind.REJECTED_SUGGESTION, MediaKind.VIDEO)
        }
    }

    private fun category(name: String) = UserCategory(
        id = UserCategoryId("category-1"),
        displayName = name,
        createdAtEpochMillis = 10,
    )

    private fun decision(
        kind: CategoryDecisionKind,
        mediaKind: MediaKind = MediaKind.IMAGE,
    ) = CategoryDecision(
        categoryId = UserCategoryId("category-1"),
        media = CategoryMediaIdentity(
            volumeName = "external_primary",
            mediaStoreId = 7,
            contentUri = "content://media/external_primary/images/media/7",
            kind = mediaKind,
            modifiedEpochSeconds = 20,
            sizeBytes = 30,
        ),
        kind = kind,
        evidenceVectorSpaceId = "space-a",
        createdAtEpochMillis = 40,
    )
}
