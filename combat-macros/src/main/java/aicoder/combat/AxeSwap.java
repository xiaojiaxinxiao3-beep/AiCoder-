package aicoder.combat;

import meteordevelopment.meteorclient.events.entity.player.DoAttackEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.mixin.KeyMappingAccessor;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

/**
 * An axe hit, then a second hit with another weapon. When you left click someone while holding an axe, the
 * axe's hit goes out as it is (an axe knocks a raised shield down); then the module selects your mace (or
 * the weapon you chose) and presses the attack key once more, so the second weapon lands while the shield
 * is down.
 *
 * <p>Both hits are ordinary ones: the first is your own click, the second is one more press of the attack
 * key after the slot change, handled by the game the way a real press is. The second hit comes right after
 * the first, so the weapon has had no time to charge: its ordinary damage is low. A mace's smash bonus
 * from falling does not depend on the charge, which is why a mace is the usual choice.
 */
public class AxeSwap extends HintModule {
    public enum Weapon {
        Mace,
        Sword,
        Slot
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgWhen = settings.createGroup("When");

    private final Setting<Weapon> weapon = sgGeneral.add(new EnumSetting.Builder<Weapon>()
        .name("second-weapon")
        .description("What the second hit is made with: the mace or the sword in your hotbar, or whatever is in the hotbar slot you set.")
        .defaultValue(Weapon.Mace)
        .build()
    );

    private final Setting<Integer> slot = sgGeneral.add(new IntSetting.Builder()
        .name("slot")
        .description("Hotbar slot of the second weapon, 1 to 9.")
        .defaultValue(2)
        .range(1, 9)
        .sliderRange(1, 9)
        .visible(() -> weapon.get() == Weapon.Slot)
        .build()
    );

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks between the axe's hit and the second hit. 0 is in the same tick, 1 is the next tick.")
        .defaultValue(1)
        .range(0, 10)
        .sliderRange(0, 5)
        .build()
    );

    private final Setting<Boolean> swapBack = sgGeneral.add(new BoolSetting.Builder()
        .name("swap-back")
        .description("Select the axe again after the second hit.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> backDelay = sgGeneral.add(new IntSetting.Builder()
        .name("swap-back-delay")
        .description("Ticks the second weapon stays selected before the axe comes back.")
        .defaultValue(3)
        .range(1, 40)
        .sliderRange(1, 20)
        .visible(swapBack::get)
        .build()
    );

    private final Setting<Boolean> blockingOnly = sgWhen.add(new BoolSetting.Builder()
        .name("only-when-blocking")
        .description("Only follow up when the target is holding a shield up at the moment of the axe's hit.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> playersOnly = sgWhen.add(new BoolSetting.Builder()
        .name("players-only")
        .description("Only follow up on players, not on mobs.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> ignoreFriends = sgWhen.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .description("Do nothing when the target is on your Meteor friends list.")
        .defaultValue(true)
        .build()
    );

    private static AxeSwap instance;

    /** Ticks until the second hit; -1 when none is owed. */
    private int strikeIn = -1;
    /** The attack key press being handled is the module's own: the slot changes as it goes through. */
    private boolean striking;
    private int axeSlot = -1, secondSlot = -1;
    /** Ticks until the axe is selected again; -1 when it is not owed. */
    private int backIn = -1;

    public AxeSwap() {
        super(AiCoderTab.MELEE, "axe-swap", "When you hit someone with an axe, switches to your mace (or another weapon) and attacks once more right after, so the second hit lands while their shield is down.");
        instance = this;
    }

    /** Whether this module is handling hits made with this item: Mace Swap leaves those alone. */
    static boolean takes(ItemStack held) {
        return instance != null && instance.isActive() && isAxe(held);
    }

    @Override
    public void onActivate() {
        strikeIn = -1;
        backIn = -1;
        striking = false;
    }

    /** The attack key was pressed. Runs before the game looks at what is in your hand. */
    @EventHandler(priority = EventPriority.HIGH)
    private void onAttack(DoAttackEvent event) {
        if (event.isCancelled() || mc.player == null || mc.level == null) return;

        if (striking) {
            // The module's own press: the second weapon goes into the hand now, and the game attacks with it
            striking = false;
            if (!(mc.hitResult instanceof EntityHitResult) || secondSlot < 0) return;
            if (mc.player.getInventory().getSelectedSlot() != axeSlot) return;
            mc.player.getInventory().setSelectedSlot(secondSlot);
            backIn = swapBack.get() ? backDelay.get() : -1;
            return;
        }

        if (strikeIn >= 0 || backIn >= 0) return;
        if (!(mc.hitResult instanceof EntityHitResult hit)) return;

        Entity target = hit.getEntity();
        if (!(target instanceof LivingEntity living) || !target.isAlive()) return;
        if (target instanceof Player player) {
            if (ignoreFriends.get() && Friends.get().isFriend(player)) return;
        } else if (playersOnly.get()) {
            return;
        }
        if (blockingOnly.get() && !living.isBlocking()) return;

        if (!isAxe(mc.player.getMainHandItem())) return;
        int found = findSecond();
        if (found < 0) {
            warning("No second weapon in the hotbar.");
            return;
        }

        axeSlot = mc.player.getInventory().getSelectedSlot();
        if (found == axeSlot) return;
        secondSlot = found;

        if (delay.get() == 0) {
            // One more press, taken by the game right after this one, in the same tick
            press();
        } else {
            strikeIn = delay.get();
        }
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null) {
            strikeIn = -1;
            backIn = -1;
            return;
        }

        if (strikeIn > 0 && --strikeIn == 0) {
            strikeIn = -1;
            // Still on the axe, and no screen in the way: otherwise the second hit is let go
            if (mc.screen == null && mc.player.getInventory().getSelectedSlot() == axeSlot) press();
        }

        if (backIn > 0 && --backIn == 0) {
            backIn = -1;
            // Only if the second weapon is still what is selected: you may have picked something else meanwhile
            if (mc.player.getInventory().getSelectedSlot() == secondSlot) mc.player.getInventory().setSelectedSlot(axeSlot);
        }
    }

    private void press() {
        striking = true;
        KeyMapping.click(((KeyMappingAccessor) mc.options.keyAttack).meteor$getKey());
    }

    private int findSecond() {
        if (weapon.get() == Weapon.Slot) return slot.get() - 1;
        for (int i = 0; i < 9; i++) {
            String name = BuiltInRegistries.ITEM.getKey(mc.player.getInventory().getItem(i).getItem()).getPath();
            if (weapon.get() == Weapon.Mace ? name.equals("mace") : name.endsWith("_sword")) return i;
        }
        return -1;
    }

    private static boolean isAxe(ItemStack stack) {
        // Registry name without the namespace, e.g. diamond_axe; a pickaxe is not an axe
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return name.endsWith("_axe");
    }
}
