package strm.essentialemfcompat;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CosmeticCatalogTest {
    @Test
    void categoryAndRuntimeSlotAreIndependent() {
        var back = CosmeticCatalog.entry("A", "A", Map.of("packs", "Back"), "BACK");
        var mismatch = CosmeticCatalog.entry("B", "B", Map.of("BACK", "Other", "event", "Event"), "WINGS");
        var wings = CosmeticCatalog.entry("C", "C", Map.of("flight", "Wings"), "WINGS");
        var reverse = CosmeticCatalog.entry("D", "D", Map.of("wings", "Other"), "BACK");
        var other = CosmeticCatalog.entry("0", "Wings", Map.of(), "HAT");
        var report = CosmeticCatalog.summarize(List.of(other, reverse, wings, mismatch, back));
        assertEquals(List.of(back, mismatch, wings, reverse, other), report.cosmetics());
        assertEquals(5, report.total());
        assertEquals(2, report.backCategoryCount());
        assertEquals(2, report.wingsCategoryCount());
        assertEquals(1, report.backInWingsSlotCount());
        assertFalse(back.matchesWingSlot());
        assertTrue(mismatch.matchesWingSlot());
        assertTrue(wings.matchesWingSlot());
        assertFalse(reverse.matchesWingSlot());
        assertFalse(other.priority());
    }
}
