package strm.emfcompat.gliders.compat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlightAnimationSupportTest {
    @Test
    void missingMatcherOnlyHandlesLiteralBytes() {
        assertEquals(Boolean.TRUE, FlightAnimationSupport.literalFallback(" 1 "));
        assertEquals(Boolean.FALSE, FlightAnimationSupport.literalFallback("0"));
        assertNull(FlightAnimationSupport.literalFallback("exists:true"));
    }

    @AfterEach
    void reset() {
        FlightAnimationSupport.reset();
    }

    @Test
    void flyingIsAnExistingTrueByte() {
        for (String query : new String[]{"1", "exists:true", "range:1-1", "!0"}) {
            assertEquals(Boolean.TRUE, FlightAnimationSupport.matchesFlying(query), query);
        }
        for (String query : new String[]{"0", "exists:false", "range:2-3", "!1"}) {
            assertEquals(Boolean.FALSE, FlightAnimationSupport.matchesFlying(query), query);
        }
    }

    @Test
    void reloadResetsDetection() {
        FlightAnimationSupport.inspectLine(null, null, false);
        assertFalse(FlightAnimationSupport.isPackFlightAware());
        FlightAnimationSupport.inspectLine("arm.rx", "nbt(abilities.flying,1)", false);
        assertTrue(FlightAnimationSupport.isPackFlightAware());
        FlightAnimationSupport.reset();
        assertFalse(FlightAnimationSupport.isPackFlightAware());
        FlightAnimationSupport.inspectLine("var.fly", null, true);
        assertTrue(FlightAnimationSupport.isPackFlightAware());
    }
}
