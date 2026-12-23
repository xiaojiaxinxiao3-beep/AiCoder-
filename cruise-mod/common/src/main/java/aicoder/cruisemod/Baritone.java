package aicoder.cruisemod;

import java.lang.reflect.Method;

/**
 * Baritone, if it happens to be installed. Everything goes through reflection so the mod loads without it.
 * Used only to walk out from under a roof before taking off.
 */
public final class Baritone {
    private static Boolean available;

    private Baritone() {
    }

    public static boolean isAvailable() {
        if (available == null) {
            try {
                Class.forName("baritone.api.BaritoneAPI");
                available = true;
            } catch (Throwable t) {
                available = false;
            }
        }

        return available;
    }

    private static Object primary() throws Exception {
        Object provider = Class.forName("baritone.api.BaritoneAPI").getMethod("getProvider").invoke(null);
        return Class.forName("baritone.api.IBaritoneProvider").getMethod("getPrimaryBaritone").invoke(provider);
    }

    private static Object call(String owner, String method, Object target) throws Exception {
        return Class.forName(owner).getMethod(method).invoke(target);
    }

    /** Walk to this column, at whatever height. @return false when Baritone could not be asked */
    public static boolean walkTo(int x, int z) {
        try {
            Class<?> goalType = Class.forName("baritone.api.pathing.goals.Goal");
            Object goal = Class.forName("baritone.api.pathing.goals.GoalXZ").getConstructor(int.class, int.class).newInstance(x, z);
            Object process = call("baritone.api.IBaritone", "getCustomGoalProcess", primary());
            Method setGoal = Class.forName("baritone.api.process.ICustomGoalProcess").getMethod("setGoalAndPath", goalType);
            setGoal.invoke(process, goal);
            return true;
        } catch (Throwable t) {
            CruiseMod.LOG.warn("Baritone is installed but could not be used", t);
            available = false;
            return false;
        }
    }

    /** False while Baritone is still calculating a path, so callers need a grace period after walkTo. */
    public static boolean isPathing() {
        try {
            Object behavior = call("baritone.api.IBaritone", "getPathingBehavior", primary());
            return (Boolean) call("baritone.api.behavior.IPathingBehavior", "isPathing", behavior);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void stop() {
        try {
            Object behavior = call("baritone.api.IBaritone", "getPathingBehavior", primary());
            call("baritone.api.behavior.IPathingBehavior", "cancelEverything", behavior);
        } catch (Throwable t) {
            // nothing to stop
        }
    }
}
