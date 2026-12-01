package aicoder.assist.modules;

import aicoder.assist.api.*;
import aicoder.assist.api.Module;
import aicoder.assist.api.Events.*;
import aicoder.assist.aurora.Toasts;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Notices in the bottom left corner when someone within sight uses up a totem ("Steve pop 3 totem") or
 * dies (with the cause, as the game's own death message gives it), each with a short sound.
 *
 * <p>Written for the injected client only; it is not generated from the Meteor addon. Everything it
 * shows is something the server already sent this client: the entity event for a totem (35) or a death
 * (3), and the death message in chat.
 */
public class Notifications extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> totems = sgGeneral.add(new BoolSetting.Builder()
        .name("totem-pops")
        .description("A notice when someone in range uses up a totem, with how many that makes.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> deaths = sgGeneral.add(new BoolSetting.Builder()
        .name("deaths")
        .description("A notice when someone in range dies, with the cause.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> self = sgGeneral.add(new BoolSetting.Builder()
        .name("self")
        .description("Also for your own totems and deaths.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> mobs = sgGeneral.add(new BoolSetting.Builder()
        .name("mobs")
        .description("Also for mobs. Off: players only.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Double> duration = sgGeneral.add(new DoubleSetting.Builder()
        .name("duration")
        .description("Seconds a notice stays.")
        .defaultValue(4)
        .range(1, 15)
        .sliderRange(1, 10)
        .build()
    );

    private final Setting<Integer> limit = sgGeneral.add(new IntSetting.Builder()
        .name("max-shown")
        .description("How many notices can show at once. The oldest leaves early when there are more.")
        .defaultValue(5)
        .range(1, 10)
        .sliderRange(1, 10)
        .build()
    );

    private final Setting<Integer> bottom = sgGeneral.add(new IntSetting.Builder()
        .name("bottom-offset")
        .description("How far above the bottom edge the lowest notice sits. Raise it to clear the chat.")
        .defaultValue(18)
        .range(0, 800)
        .sliderRange(0, 400)
        .build()
    );

    private final Setting<Double> size = sgGeneral.add(new DoubleSetting.Builder()
        .name("size")
        .description("How large the notices are. 1 is the size of the menu's own text.")
        .defaultValue(1.3)
        .range(0.7, 2.5)
        .sliderRange(0.7, 2.5)
        .build()
    );

    private final Setting<Boolean> sound = sgGeneral.add(new BoolSetting.Builder()
        .name("sound")
        .description("Plays a short chime with each notice: a high one for a totem, a low one for a death.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> volume = sgGeneral.add(new DoubleSetting.Builder()
        .name("volume")
        .description("How loud the chime is.")
        .defaultValue(0.6)
        .range(0, 1)
        .sliderRange(0, 1)
        .build()
    );

    /** A death whose cause has not arrived yet, or a death message whose death has not. */
    private static final class Recent {
        String name, text;
        Toasts.Toast toast;
        long time;
    }

    private static final long PAIR_MS = 1500;
    private final Map<UUID, Integer> pops = new HashMap<>();
    private final List<Recent> died = new ArrayList<>(), said = new ArrayList<>();
    private Object world;

    public Notifications() {
        super(Category.UTILITY, "notifications", "Notices in the bottom left corner when someone nearby uses up a totem or dies, with a sound.");
    }

    @Override
    public void onActivate() {
        pops.clear();
        died.clear();
        said.clear();
    }

    @Override
    public void onDeactivate() {
        Toasts.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        // Counts belong to one world; the same player met again elsewhere starts from nothing
        if (mc.level != world) {
            world = mc.level;
            pops.clear();
        }
        long now = System.currentTimeMillis();
        died.removeIf(r -> now - r.time > PAIR_MS);
        said.removeIf(r -> now - r.time > PAIR_MS);
    }

    @EventHandler
    private void onStatus(EntityStatusEvent event) {
        if (event.status != 35 && event.status != 3) return;
        if (!(event.entity instanceof LivingEntity living) || !wanted(living)) return;
        String name = Toasts.clean(living.getName().getString());

        if (event.status == 35) {
            int count = pops.merge(living.getUUID(), 1, Integer::sum);
            if (!totems.get()) return;
            Toasts.push(Toasts.POP, "TOTEM POP", name, "pop", String.valueOf(count), "totem", duration.get(), limit.get());
            chime(false);
            return;
        }

        Integer count = pops.remove(living.getUUID());
        if (!deaths.get()) return;
        String tag = count == null ? "DEATH" : "DEATH  /  " + count + (count == 1 ? " POP" : " POPS");
        Recent recent = new Recent();
        recent.name = name;
        recent.time = System.currentTimeMillis();
        recent.toast = Toasts.push(Toasts.DEATH, tag, name, "died", null, null, duration.get() + 1, limit.get());
        // The death message may have come just before the death itself
        for (Recent line : said) {
            if (cause(recent, line.text)) {
                said.remove(line);
                recent = null;
                break;
            }
        }
        if (recent != null) died.add(recent);
        chime(true);
    }

    /** The game's own death message ("Steve was slain by Zombie") names the victim first. */
    @EventHandler
    private void onMessage(SystemMessageEvent event) {
        if (!deaths.get()) return;
        boolean death = event.message.getContents() instanceof TranslatableContents words && words.getKey().startsWith("death.");
        String text = Toasts.clean(event.message.getString());

        for (Recent recent : died) {
            // A server that words its own death messages sends plain text; the name at the front is the only clue then
            if ((death || text.startsWith(recent.name + " ")) && cause(recent, text)) {
                died.remove(recent);
                return;
            }
        }
        if (death) {
            Recent line = new Recent();
            line.text = text;
            line.time = System.currentTimeMillis();
            said.add(line);
        }
    }

    /** Gives the death notice its cause if {@code text} is about that victim. */
    private boolean cause(Recent death, String text) {
        if (!text.startsWith(death.name + " ") && !text.contains(death.name)) return false;
        death.toast.detail = text.startsWith(death.name + " ") ? text.substring(death.name.length() + 1) : text;
        return true;
    }

    @EventHandler
    private void onHud(HudEvent event) {
        Toasts.render(event.graphics, bottom.get(), size.get());
    }

    private boolean wanted(Entity entity) {
        if (entity == mc.player) return self.get();
        return entity instanceof Player || mobs.get();
    }

    private void chime(boolean death) {
        if (!sound.get() || volume.get() <= 0) return;
        float loud = (float) (double) volume.get();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(death ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_CHIME.value(), death ? 0.6f : 1.5f, loud));
    }
}
