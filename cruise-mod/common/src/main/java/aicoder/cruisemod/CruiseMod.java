package aicoder.cruisemod;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CruiseMod implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("AiCoder Cruise");

    public static Config config = new Config();
    public static final Cruise CRUISE = new Cruise();

    @Override
    public void onInitializeClient() {
        config = Config.load();
        LOG.info("AiCoder elytra cruise loaded, type /cruise help in game");
    }

    /** Called by MinecraftMixin at the start of every client tick. */
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            // Left the world: do not carry on flying in the next one
            if (CRUISE.isActive()) CRUISE.disable(mc, null);
            return;
        }

        if (CRUISE.isActive() && !mc.isPaused()) CRUISE.tick(mc);
    }
}
