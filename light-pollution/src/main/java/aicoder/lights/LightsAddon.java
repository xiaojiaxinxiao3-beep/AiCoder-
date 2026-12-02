package aicoder.lights;

import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.item.Items;
import org.slf4j.Logger;

/** Eleven modules that change nothing about how the game plays: they only draw. */
public class LightsAddon extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();
    public static final Category CATEGORY = new Category("Lights", Items.GLOWSTONE_DUST.getDefaultStack());

    @Override
    public void onInitialize() {
        LOG.info("Initializing AiCoder Light Pollution");

        Modules modules = Modules.get();
        modules.add(new JumpRing());
        modules.add(new MeteorOrbit());
        modules.add(new HitWave());
        modules.add(new DragTrail());
        modules.add(new TotemSoul());
        modules.add(new SkyAurora());
        modules.add(new ColorHaze());
        modules.add(new PlaceShrink());
        modules.add(new BreakGrow());
        modules.add(new HitBox());
        modules.add(new MaceWave());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "aicoder.lights";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("xiaojiaxinxiao3-beep", "AiCoder-");
    }
}
