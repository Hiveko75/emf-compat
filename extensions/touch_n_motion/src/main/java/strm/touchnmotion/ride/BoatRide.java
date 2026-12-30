package strm.touchnmotion.ride;


import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import strm.touchnmotion.interaction.Body;
import strm.touchnmotion.interaction.Candidate;
import strm.touchnmotion.interaction.Ease;
import strm.touchnmotion.interaction.EntityStates;
import strm.touchnmotion.interaction.InteractionContext;
import strm.touchnmotion.interaction.InteractionProvider;
import strm.emfcompat.core.ik.Skeleton;
import strm.touchnmotion.interaction.Smoothing;
import strm.touchnmotion.motion.Spring;
import strm.touchnmotion.torso.TorsoLean;
import strm.emfcompat.core.ConfigRegistry;
import strm.emfcompat.core.EMFCompatConfig;
import strm.emfcompat.core.ik.IKFrame;

import java.util.List;
import java.util.UUID;

/**
 * Rowing a boat: the hands of the one who rows are on the handles of the two paddles, where the
 * game draws them, and go round with them stroke by stroke. The body does the work. The rower
 * faces the bow and the paddles turn on the gunwales, so the stroke is a push: the blade goes back
 * through the water as the handle is driven forward. The body goes into that push - forward, and
 * further the heavier the blade - and sits back up as the blade comes round through the air.
 * Rowing on one side only that hand moves, the chest turns after it and the body leans over the
 * oar that is loaded. A passenger is left as the pack has them.
 *
 * <p>A paddle's handle is only a few pixels from where the rower's shoulder would be sitting
 * upright - much nearer than an arm is long - so the rower sits a little back and leans back from
 * the waist by as much as puts each shoulder an arm's length from its handle: far back with the
 * handles home at the body, nearly upright with them driven out. That lean is the stroke's swing;
 * one shoulder needing to be further back than the other is the chest's turn.</p>
 *
 * <p>How heavy a stroke is is read off the paddle itself: how fast its handle is driven out, and
 * how deep its blade is at that moment. The torso is carried by springs, so it gathers and gives
 * up its swing instead of following the handles point for point.</p>
 *
 * <p>The paddles are the boat model's ({@code BoatModel.animatePaddle}), turned as the boat's
 * renderer turns them; they move on every client, so this shows for any player.</p>
 */
public final class BoatRide implements InteractionProvider {

    public static final BoatRide INSTANCE = new BoatRide();
    public static final String KEY_ENABLED = "ride.boat";

    private static final Candidate.Timing TIMING = new Candidate.Timing(0.18, 0, 0.03);
    /** As a share of the arm: a handle further than this is let go of. */
    private static final float MAX_REACH = 1.7f;

    /** Boat model pixels: where a paddle turns, and where on it the hand is - the inboard end of its shaft. */
    private static final float PIVOT_X = 3f, PIVOT_Y = -5f, RAFT_PIVOT_Y = -4f, PIVOT_Z = 9f, PADDLE_ROLL = 0.19634955f;
    private static final Vector3f HANDLE = new Vector3f(0f, 1f, -4f);

    /** Radians: the lean into a full push, over what the handles themselves ask. */
    private static final float HAUL = 0.05f;
    /** Model pixels: how far back the rower sits from where the game seats them, the torso from waist to shoulder, the arm to the middle of the fist, half the shoulders' width. */
    private static final float SIT_BACK = 3f, TORSO = Riders.TORSO, GRIP = Riders.FIST, HALF_SHOULDERS = 5f;
    /** Model pixels: as far as a shoulder gives to bring its fist home. */
    private static final float SHRUG = 2.5f;
    /** Radians: as far back as the rower leans, and as far as the chest turns. */
    private static final float LEAN_LIMIT = 1.0f, TURN_LIMIT = 0.62f;
    /** Radians: the lean over an oar pushed alone, and the chest's turn after it. */
    private static final float HEEL = 0.08f, LONE_TURN = 0.16f;
    /** Boat model pixels: the top of a side plank, and how far along it a hand is looked for. */
    private static final float GUNWALE_Y = -3.6f, GUNWALE_Z = 9f, GUNWALE_HALF = 12f;
    /** Aiming a boat's cannon: radians the torso leans forward over it, and seconds the hands take to it and back. */
    private static final float AIM_LEAN = 0.22f;
    private static final double AIM_SECONDS = 0.18;
    /** Seconds: the springs' half-life, and how far ahead they are read. */
    private static final double SPRING = 0.04, LEAD = 0.12, SLIDE_SECONDS = 0.12;

    static final class State {
        final PaddleStroke[] strokes = {new PaddleStroke(), new PaddleStroke()};
        final Spring pitch = new Spring(), yaw = new Spring(), roll = new Spring();
        boolean riding;
        float seated;
        /** How far the hands are on a cannon's breech instead of the paddles, and where on it they last were. */
        float aim;
        final BreechTargets breech = new BreechTargets();
        final float[] free = new float[2], along = new float[2];
        final boolean[] resting = new boolean[2];
        final float[] miss = new float[2], gap = new float[2];
        final strm.touchnmotion.DebugLog.Pace trace = new strm.touchnmotion.DebugLog.Pace();
        final Vector3f[] handle = {new Vector3f(), new Vector3f()};

        void clear() {
            riding = false;
            pitch.set(0);
            yaw.set(0);
            roll.set(0);
            for (PaddleStroke stroke : strokes) stroke.clear();
            seated = 0;
            aim = 0;
            breech.clear();
        }

        float restWeight(int hand) {
            float weight = Ease.smooth(strokes[1 - hand].rowing() * (1f - strokes[hand].rowing()));
            free[hand] = weight;
            if (weight < 1e-3f) resting[hand] = false;
            return weight;
        }

        float aimAt(Vec3[] grips, Vec3 origin, float heading, double dt) {
            if (grips != null) {
                breech.capture(heading,
                        grips[0].x - origin.x, grips[0].y - origin.y, grips[0].z - origin.z,
                        grips[1].x - origin.x, grips[1].y - origin.y, grips[1].z - origin.z);
            }
            aim += ((grips != null ? 1f : 0f) - aim) * Smoothing.follow(dt, AIM_SECONDS);
            return breech.present() ? Ease.smooth(aim) : 0f;
        }

        void balance(Vector3f rightAt, Vector3f leftAt, float aiming, double dt) {
            float both = Math.max(strokes[0].rowing(), strokes[1].rowing());
            float load = (strokes[0].load() + strokes[1].load()) * 0.5f;
            handle[0].set(rightAt);
            handle[1].set(leftAt);
            // How far back each shoulder has to be for its hand to lie on its handle.
            float leanRight = lean(rightAt, -HALF_SHOULDERS), leanLeft = lean(leftAt, HALF_SHOULDERS);
            // Back is -xRot. The lean is the rowing hands'; a hand on the gunwale goes where the body takes it.
            float holdRight = 1f - free[0], holdLeft = 1f - free[1];
            float pitchTarget = -(leanRight * holdRight + leanLeft * holdLeft) / Math.max(1e-3f, holdRight + holdLeft) + load * 2f * HAUL * both;
            // What one shoulder needs over the other is the chest's turn. As the game turns the body for a swing,
            // +yRot takes the right shoulder back: the paddles out of step, each shoulder goes with its own.
            float apart = TORSO * (Mth.sin(leanRight) - Mth.sin(leanLeft)) * Math.min(holdRight, holdLeft);
            float yawTarget = Mth.clamp((float) Math.asin(Mth.clamp(apart / (2f * HALF_SHOULDERS), -1f, 1f)), -TURN_LIMIT, TURN_LIMIT);
            // One hand rowing alone: its shoulder goes a little after it as it is driven out - the right one forward is -yRot.
            yawTarget -= (strokes[0].out() * free[1] - strokes[1].out() * free[0]) * LONE_TURN;
            float rollTarget = (strokes[0].load() - strokes[1].load()) * HEEL;
            if (aiming > 1e-3f) {
                // Over the cannon: forward from the waist, the chest square to it.
                pitchTarget = Mth.lerp(aiming, pitchTarget, AIM_LEAN);
                yawTarget *= 1f - aiming;
                rollTarget *= 1f - aiming;
            }
            this.pitch.update(pitchTarget, SPRING, dt);
            this.yaw.update(yawTarget, SPRING, dt);
            this.roll.update(rollTarget, SPRING, dt);
        }
    }

    private static final EntityStates<State> STATES = new EntityStates<>(State::new);

    private BoatRide() {
    }

    public static void register(ConfigRegistry.Group config) {
        config.addBoolean(KEY_ENABLED, "Row a boat", true,
                "On", "Rowing a boat, the hands are on the paddles' handles and the body rocks with each stroke.",
                "Off", "Leave the pose in a boat to EMF.");
    }

    @Override
    public String id() {
        return "BoatRide";
    }

    @Override
    public String packState() {
        return "tnm_ride";
    }

    @Override
    public boolean armsFree() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return EMFCompatConfig.getBoolean(KEY_ENABLED, true);
    }

    @Override
    public void collect(InteractionContext context, List<Candidate> out) {
        AbstractClientPlayer player = context.player();
        State state = STATES.seen(player.getUUID(), context.now()).value;
        var vehicle = player.getVehicle();
        if (!(vehicle instanceof Boat boat) || boat.getFirstPassenger() != player) {
            if (state.riding) {
                TorsoLean.drop(player.getUUID());
                state.clear();
            }
            context.decide(vehicle instanceof Boat ? "passenger" : "off");
            return;
        }
        row(context, out, boat, state);
    }

    private void row(InteractionContext context, List<Candidate> out, Boat boat, State state) {
        AbstractClientPlayer player = context.player();
        float partial = strm.touchnmotion.platform.Platform.partialTick(false);
        IKFrame frame = context.frame();
        Vec3 first = handle(boat, 0, partial), second = handle(boat, 1, partial);
        Vector3f a = Body.model(frame, first), b = Body.model(frame, second);
        // The model's right is -x.
        boolean firstRight = a.x < b.x;
        Vec3 right = firstRight ? first : second, left = firstRight ? second : first;
        Vector3f rightAt = firstRight ? a : b, leftAt = firstRight ? b : a;

        state.riding = true;
        double dt = context.dt();
        Riders.carried(player);
        int rightSide = firstRight ? 0 : 1;
        int leftSide = 1 - rightSide;
        boolean pulling = sampleStroke(state.strokes[0], boat, frame, rightSide, partial, -rightAt.z, dt);
        // Both springs must advance even when the first paddle is active.
        pulling |= sampleStroke(state.strokes[1], boat, frame, leftSide, partial, -leftAt.z, dt);
        state.seated += (1f - state.seated) * Smoothing.follow(dt, 0.25);
        // Rowing on one side the other paddle does not move: that hand is laid on the gunwale instead, to steady the body.
        Vec3 rightGrip = restingGrip(context, state, boat, 0, rightSide, right, partial);
        Vec3 leftGrip = restingGrip(context, state, boat, 1, leftSide, left, partial);
        // Aiming a boat's cannon the hands leave the paddles for its breech, and go round with it.
        Vec3[] breech = CannonAim.grips(boat, player, partial, context.now());
        Vec3 origin = boat.getPosition(partial);
        float heading = (float) Math.toRadians(Mth.lerp(partial, boat.yRotO, boat.getYRot()));
        float aim = state.aimAt(breech, origin, heading, dt);
        if (aim > 1e-3f) {
            var r = state.breech.right(heading);
            var l = state.breech.left(heading);
            rightGrip = rightGrip.lerp(origin.add(r.x, r.y, r.z), aim);
            leftGrip = leftGrip.lerp(origin.add(l.x, l.y, l.z), aim);
        }
        // Only transform the final grip, even if both the seat and cannon contributed.
        if (!rightGrip.equals(right)) rightAt = Body.model(frame, rightGrip);
        if (!leftGrip.equals(left)) leftAt = Body.model(frame, leftGrip);
        state.balance(rightAt, leftAt, aim, dt);
        boolean held = Riders.hold(out, id(), TIMING, frame, rightGrip, leftGrip, MAX_REACH);
        context.decide(action(held, aim, pulling));
    }

    private static Vec3 restingGrip(InteractionContext context, State state, Boat boat, int hand,
                                    int side, Vec3 handle, float partial) {
        float free = state.restWeight(hand);
        if (free < 1e-3f) return handle;
        Vector3f pivot = shoulder(hand == 0 ? -HALF_SHOULDERS : HALF_SHOULDERS, -state.pitch.value, SIT_BACK);
        Vec3 rest = gunwale(state.along, state.resting, hand, boat, side, context.frame(), pivot, partial, context.dt());
        return handle.lerp(rest, free);
    }

    static String action(boolean held, float aim, boolean pulling) {
        if (!held) return "out-of-reach";
        if (aim > 0.5f) return "aim";
        return pulling ? "row" : "hold";
    }

    private static boolean sampleStroke(PaddleStroke stroke, Boat boat, IKFrame frame, int side, float partial,
                                     float position, double dt) {
        boolean active = boat.getPaddleState(side);
        float middle = -Body.model(frame, handle(boat, side, 0f, 0.5f, partial)).z;
        float far = -Body.model(frame, handle(boat, side, 0f, 1f, partial)).z;
        stroke.update(active, dt, position, middle, far, boat.getRowingTime(side, partial));
        return active;
    }

    /** What the stroke asks of the torso; {@code null} out of a boat. */
    public static TorsoLean.Hint torsoHint(UUID uuid) {
        State state = STATES.fresh(uuid);
        if (state == null || !state.riding || !INSTANCE.isEnabled()) return null;
        // Read a little ahead: the torso follows what it is asked with a lag of its own.
        float lead = (float) LEAD;
        return TorsoLean.Hint.turn(state.pitch.value + state.pitch.velocity * lead, state.yaw.value + state.yaw.velocity * lead,
                state.roll.value + state.roll.velocity * lead);
    }

    /**
     * How far back from upright, radians, the torso leans from the waist for the shoulder at
     * {@code side} (model x) to be an arm's length from {@code handle}: the shoulder goes back and
     * down as the lean grows, so the distance only grows with it and is found by halving.
     */
    private static float lean(Vector3f handle, float side) {
        float low = 0f, high = LEAN_LIMIT;
        if (reach(handle, side, high) < GRIP) return high;
        if (reach(handle, side, low) > GRIP) return low;
        for (int i = 0; i < 14; i++) {
            float mid = (low + high) * 0.5f;
            if (reach(handle, side, mid) < GRIP) low = mid;
            else high = mid;
        }
        return (low + high) * 0.5f;
    }

    static Vector3f shoulder(float side, float lean, float back) {
        return Riders.shoulder(side, lean, back);
    }

    /** Brings a fist onto its place: the arm turned onto it from where the shoulder is, and what is left taken up at the shoulder. */
    public static float settle(net.minecraft.client.model.geom.ModelPart arm, Vector3f at, float weight) {
        strm.emfcompat.core.ik.OneBoneIK.turnTowards(arm, at, weight, true);
        Vector3f left = new Vector3f(at).sub(Body.tip(arm, GRIP));
        float gap = left.length();
        if (gap > SHRUG) left.normalize(SHRUG);
        arm.x += left.x * weight;
        arm.y += left.y * weight;
        arm.z += left.z * weight;
        return gap;
    }

    /** How far the one who rows {@code boat} leans back now, radians; 0 with nobody rowing. */
    static float rowerLean(Boat boat) {
        State state = boat.getFirstPassenger() == null ? null : STATES.fresh(boat.getFirstPassenger().getUUID());
        return state == null || !state.riding ? 0f : -state.pitch.value;
    }

    /** From the shoulder to the handle with the torso leant back by {@code lean}: the waist is at y 12, back is +z. */
    private static float reach(Vector3f handle, float side, float lean) {
        float y = Skeleton.WAIST.y - TORSO * Mth.cos(lean), z = SIT_BACK + TORSO * Mth.sin(lean);
        return (float) Math.sqrt((handle.x - side) * (handle.x - side) + (handle.y - y) * (handle.y - y) + (handle.z - z) * (handle.z - z));
    }

    /** The rower, seated a little back; before anything that works from where the parts are. */
    public static void seat(UUID uuid, java.util.function.Function<String, net.minecraft.client.model.geom.ModelPart> parts) {
        State state = STATES.fresh(uuid);
        if (state == null || !state.riding || !INSTANCE.isEnabled()) return;
        Riders.shift(parts, SIT_BACK * state.seated, 0f);
    }

    /**
     * Where on the gunwale of paddle {@code side}'s side a hand rests: the place along its top an
     * arm's length from the shoulder at {@code centre} (model pixels), before the body rather than behind it.
     */
    static Vec3 gunwale(float[] slid, boolean[] laid, int hand, Boat boat, int side, IKFrame frame, Vector3f centre, float partial, double dt) {
        float z0 = side == 0 ? GUNWALE_Z : -GUNWALE_Z;
        Vec3 from = world(boat, new Vector3f(-GUNWALE_HALF, GUNWALE_Y, z0), partial), to = world(boat, new Vector3f(GUNWALE_HALF, GUNWALE_Y, z0), partial);
        Vector3f a = Body.model(frame, from), b = Body.model(frame, to);
        // The end before the body first: forward is -z.
        if (a.z > b.z) {
            Vector3f swap = a;
            a = b;
            b = swap;
            Vec3 other = from;
            from = to;
            to = other;
        }
        // Where the sphere of an arm's length round the shoulder cuts the plank's top: solved, not searched, so the
        // place moves as evenly as the shoulder does. Of the two cuts the one before the body.
        Vector3f along = new Vector3f(b).sub(a), off = new Vector3f(a).sub(centre);
        float qa = along.lengthSquared(), qb = 2f * off.dot(along), qc = off.lengthSquared() - GRIP * GRIP;
        float found = qb * qb - 4f * qa * qc;
        // Too far for a cut: the place nearest the shoulder.
        float t = found < 0f ? -qb / (2f * qa) : (-qb - (float) Math.sqrt(found)) / (2f * qa);
        t = Mth.clamp(t, 0f, 1f);
        // The hand slides along the plank after the body; eased, so that what little the shoulder shakes does not show in it.
        if (!laid[hand]) {
            slid[hand] = t;
            laid[hand] = true;
        }
        slid[hand] += (t - slid[hand]) * Smoothing.follow(dt, SLIDE_SECONDS);
        return from.lerp(to, slid[hand]);
    }

    /**
     * The last word on a hand that rows or rests: the arm is turned onto its place from where the
     * shoulder has ended up, and what is still left between fist and place - the torso follows its
     * lean a moment late - is taken up at the shoulder. After everything else has posed the arms.
     */
    public static void grip(UUID uuid, java.util.function.Function<String, net.minecraft.client.model.geom.ModelPart> parts) {
        State state = STATES.fresh(uuid);
        if (state == null || !state.riding || !INSTANCE.isEnabled()) return;
        Riders.grip(uuid, parts, INSTANCE.id(), state.handle, state.gap);
        if (strm.touchnmotion.DebugLog.trace() && state.trace.due(50_000_000L)) {
            net.minecraft.client.model.geom.ModelPart body = parts.apply("body");
            for (int hand = 0; hand < 2; hand++) {
                net.minecraft.client.model.geom.ModelPart arm = parts.apply(hand == 0 ? "right_arm" : "left_arm");
                if (arm != null) state.miss[hand] = Body.tip(arm, GRIP).distance(state.handle[hand]);
            }
            org.slf4j.LoggerFactory.getLogger("EMFCompatRide").info("[BoatTrace] missR={} missL={} gapR={} gapL={} freeR={} freeL={} pitch={} yaw={} handleR={} asked={} seated={}",
                    state.miss[0], state.miss[1], state.gap[0], state.gap[1], state.free[0], state.free[1],
                    body == null ? 0 : Math.toDegrees(body.xRot), body == null ? 0 : Math.toDegrees(body.yRot), state.handle[0], Math.toDegrees(state.pitch.value), state.seated);
        }
    }

    /** The handle of paddle {@code side} (0 or 1, as the boat counts them) in the world, as the boat is drawn. */
    static Vec3 handle(Boat boat, int side, float partial) {
        float time = boat.getRowingTime(side, partial);
        return handle(boat, side, (Mth.sin(-time) + 1f) / 2f, (Mth.sin(-time + 1f) + 1f) / 2f, partial);
    }

    /** The same with the paddle {@code dip} of the way up from its deepest and {@code sweep} of the way through its sweep, both 0..1. */
    private static Vec3 handle(Boat boat, int side, float dip, float sweep, float partial) {
        // Not the game's clampedLerp: it takes its arguments in another order from 1.21.2 on.
        float pitch = Mth.lerp(Mth.clamp(dip, 0f, 1f), -(float) Math.PI / 3f, -0.2617994f);
        float yaw = Mth.lerp(Mth.clamp(sweep, 0f, 1f), -(float) Math.PI / 4f, (float) Math.PI / 4f);
        if (side == 1) yaw = (float) Math.PI - yaw;
        float pivotY = strm.touchnmotion.platform.ServerSide.isRaft(boat) ? RAFT_PIVOT_Y : PIVOT_Y;
        // The part: its own turn (ZYX, as ModelPart applies it), then its pivot; side 1 starts turned half round.
        return world(boat, new Quaternionf().rotationZYX(PADDLE_ROLL, yaw, pitch).transform(new Vector3f(HANDLE))
                .add(BoatSeats.riderAft(boat) ? PIVOT_X - (float) (BoatSeats.aft(boat) * 16) : PIVOT_X, pivotY, side == 0 ? PIVOT_Z : -PIVOT_Z), partial);
    }

    /** A point of the boat's model, pixels, in the world as the boat's renderer draws it: up 0.375, turned to the boat's yaw, flipped, a quarter turn. */
    private static Vec3 world(Boat boat, Vector3f point, float partial) {
        point.div(16f);
        float boatYaw = Mth.lerp(partial, boat.yRotO, boat.getYRot());
        new Quaternionf().rotationY((float) Math.PI / 2f).transform(point);
        point.mul(-1f, -1f, 1f);
        new Quaternionf().rotationY((float) Math.toRadians(180f - boatYaw)).transform(point);
        return boat.getPosition(partial).add(point.x, point.y + 0.375, point.z);
    }
}
