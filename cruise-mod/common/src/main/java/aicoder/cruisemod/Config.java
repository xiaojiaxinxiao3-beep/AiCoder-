package aicoder.cruisemod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Everything the player can change, saved as config/aicoder-cruise.json. Field names are the file's keys. */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("aicoder-cruise.json");

    // Direction: "locked" keeps the heading the player had when turning the mod on, "yaw" follows the yaw field, "free" leaves it to the mouse
    public String direction = "locked";
    public double yaw = 0;
    /** Degrees per tick. Measured: a U-turn at 4 costs enough speed to need fireworks, at 2 it costs none. */
    public double turnSpeed = 2;

    // Height
    public int minHeight = 320;
    public int maxHeight = 360;

    // Takeoff
    public boolean autoTakeoff = true;
    public double climbPitch = -75;
    public double minClimbSpeed = 0.8;
    public int fireworkCooldown = 12;
    public boolean useBaritone = true;

    // Safety
    public int minElytraDurability = 10;
    public boolean replenishFireworks = true;

    // Scan: a rectangle swept back and forth, passes scanGap chunks apart
    public boolean scanAreaSet = false;
    public int scanX1, scanZ1, scanX2, scanZ2;
    public int scanGap = 8;
    /** "hold" circles over the last point when done, "stop" turns the mod off. */
    public String afterScan = "hold";
    /** Leg the scan has reached, so it can be resumed after a restart. -1 = no scan in progress. */
    public int scanLeg = -1;
    /** Corner the scan started from (0-3), needed to rebuild the same route when resuming. */
    public int scanStartCorner = 0;

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config config = GSON.fromJson(Files.readString(FILE), Config.class);
                if (config != null) return config;
            }
        } catch (Exception e) {
            CruiseMod.LOG.error("Could not read {}, using defaults", FILE, e);
        }

        return new Config();
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (Exception e) {
            CruiseMod.LOG.error("Could not write {}", FILE, e);
        }
    }

    /** Top of the glide. A dive shorter than 40 blocks does not build the speed to climb back. */
    public int top() {
        return Math.max(maxHeight, minHeight + 40);
    }
}
