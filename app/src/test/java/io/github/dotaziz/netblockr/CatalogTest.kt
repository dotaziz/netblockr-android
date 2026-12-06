package io.github.dotaziz.netblockr

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogTest {
    @Test
    fun listNamesMatchStevenBlackVariants() {
        assertEquals("unified", Catalog.listName(emptySet()))
        assertEquals("porn", Catalog.listName(setOf("porn")))
        assertEquals("fakenews-porn", Catalog.listName(setOf("porn", "fakenews")))
        assertEquals("fakenews-gambling-porn", Catalog.listName(setOf("gambling", "porn", "fakenews")))
        assertEquals("gambling", Catalog.listName(setOf("gambling", "social")))
    }
}
