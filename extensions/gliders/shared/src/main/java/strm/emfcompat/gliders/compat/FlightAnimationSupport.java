package strm.emfcompat.gliders.compat;

/**
 * Tracks whether the currently loaded animation pack actually has a flight
 * animation: either it reads {@code nbt(abilities.flying, ...)} directly, or it
 * defines a {@code var.fly} / {@code varb.fly} variable.
 *
 * <p>The paragliding spoof mixins are gated on this flag: if the pack has no
 * flight animation, spoofing {@code abilities.flying} would change nothing
 * visible, so the whole spoof path stays inert.
 *
 * <p>The flag is recomputed on every resource reload: reset from
 * {@code EMFManager.resetInstance()} and raised by
 * {@code AnimationDetectionMixin} when the player model's animation handler is
 * received.
 */
public final class FlightAnimationSupport {

    private static volatile boolean packFlightAware;
    private static final java.util.Map<String, Boolean> FLIGHT_QUERIES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Evaluate ETF's query against an existing, true abilities.flying byte. */
    public static Boolean matchesFlying(String query) {
        return FLIGHT_QUERIES.computeIfAbsent(query, instruction -> {
            try {
                var test = traben.entity_texture_features.features.property_reading.properties.optifine_properties
                        .NBTProperty.NBTTester.of("abilities.flying", instruction);
                return test.inverts() != test.tester().apply(net.minecraft.nbt.ByteTag.valueOf(true));
            } catch (Exception | LinkageError unavailable) {
                // Older ETF builds may lack the matcher. Defer unknown queries to EMF.
                return literalFallback(instruction);
            }
        });
    }

    static Boolean literalFallback(String instruction) {
        return switch (instruction.trim()) {
            case "1" -> Boolean.TRUE;
            case "0" -> Boolean.FALSE;
            default -> null;
        };
    }

    private FlightAnimationSupport() {
    }

    /**
     * Whether the active pack contains a flight animation for the player model.
     */
    public static boolean isPackFlightAware() {
        return packFlightAware;
    }

    /**
     * Called at the start of an EMF reload, before any model is set up.
     */
    public static void reset() {
        packFlightAware = false;
        FLIGHT_QUERIES.clear();
    }

    /**
     * Inspects one animation line of the player model and raises the flag if it
     * is flight-related. Idempotent; never lowers the flag once raised.
     */
    public static void inspectLine(String animKey, String expression, boolean isVar) {
        if (packFlightAware) return;
        if (expression != null && expression.contains("abilities.flying")) {
            packFlightAware = true;
            return;
        }
        if (isVar && animKey != null && (animKey.equals("var.fly") || animKey.equals("varb.fly"))) {
            packFlightAware = true;
        }
    }
}
