package dev.yolexpi.ultimateeconomy.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FeatureMenuTest {
    @Test
    void calculatesPagesForLargeFeatureLists() {
        assertEquals(1, FeatureMenu.totalPages(0));
        assertEquals(1, FeatureMenu.totalPages(1));
        assertEquals(1, FeatureMenu.totalPages(28));
        assertEquals(2, FeatureMenu.totalPages(29));
        assertEquals(2, FeatureMenu.totalPages(56));
        assertEquals(3, FeatureMenu.totalPages(57));
        assertEquals(11, FeatureMenu.totalPages(300));
    }

    @Test
    void clampsPageToAvailableRange() {
        assertEquals(0, FeatureMenu.clampPage(-5, 0));
        assertEquals(0, FeatureMenu.clampPage(4, 28));
        assertEquals(1, FeatureMenu.clampPage(99, 29));
        assertEquals(10, FeatureMenu.clampPage(10, 300));
    }

    @Test
    void contentSlotsMapToSequentialIndices() {
        assertEquals(0, FeatureMenu.contentIndex(10));
        assertEquals(6, FeatureMenu.contentIndex(16));
        assertEquals(7, FeatureMenu.contentIndex(19));
        assertEquals(27, FeatureMenu.contentIndex(43));
        assertEquals(-1, FeatureMenu.contentIndex(9));
        assertEquals(-1, FeatureMenu.contentIndex(17));
        assertEquals(-1, FeatureMenu.contentIndex(45));
        assertEquals(-1, FeatureMenu.contentIndex(-1));
    }
}
