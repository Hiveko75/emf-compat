package strm.touchnmotion.blockuse.create;

import org.junit.jupiter.api.Test;
import strm.touchnmotion.ClientFixture;

import static org.junit.jupiter.api.Assertions.*;

class ValuePanelTest extends ClientFixture {
    @Test
    void onlyTheExactCreateWrenchQualifies() {
        assertTrue(ValuePanel.isWrench("create", "wrench"));
        assertFalse(ValuePanel.isWrench("other", "wrench"));
        assertFalse(ValuePanel.isWrench("create", "painted_wrench"));
        assertFalse(ValuePanel.isWrench("create", "tools/wrench"));
    }
}
