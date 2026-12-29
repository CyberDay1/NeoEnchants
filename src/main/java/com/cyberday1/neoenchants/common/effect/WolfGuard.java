package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.wolf.Wolf;
*///?} else {
import net.minecraft.world.entity.animal.Wolf;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Heel limits pursuit around the owner. Retreat takes precedence even for a nearby threat. */
public final class WolfGuard {
    private static final double HEEL_RADIUS_SQR = 8 * 8;
    private static final String BROKEN = NeoEnchants.MOD_ID + ":retreat_broken";

    private WolfGuard() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingChangeTargetEvent event) -> {
            LivingEntity target = event.getNewAboutToBeSetTarget();
            if (target != null && event.getEntity() instanceof Wolf wolf && wolf.level() instanceof ServerLevel
                && wolf.isTame() && refuse(wolf, target)) {
                event.setCanceled(true);
            }
        });
        // A replacement can be sheared before the next AI tick. Observe the equipped stack before vanilla removes it.
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) -> {
            if (event.getTarget() instanceof Wolf wolf && wolf.level() instanceof ServerLevel && wolf.isTame()) {
                clearIfArmored(wolf);
            }
        });
    }

    private static void clearIfArmored(Wolf wolf) {
        if (!wolf.getBodyArmorItem().isEmpty()) {
            wolf.getPersistentData().remove(BROKEN);
        }
    }

    private static boolean refuse(Wolf wolf, LivingEntity target) {
        if (retreating(wolf)) { return true; }
        ItemStack armor = wolf.getBodyArmorItem();
        if (!armor.is(Items.WOLF_ARMOR) || EnchantmentLimits.itemLevel(wolf.level(), ModEnchantments.HEEL, armor) == 0) {
            return false;
        }
        LivingEntity owner = wolf.getOwner();
        return owner == null || !owner.isAlive() || owner.level() != wolf.level()
            || wolf.distanceToSqr(owner) > HEEL_RADIUS_SQR || target.distanceToSqr(owner) > HEEL_RADIUS_SQR;
    }

    /** The target or owner can walk out of range without another target-change event. */
    public static void beforeAi(Wolf wolf) {
        if (!(wolf.level() instanceof ServerLevel) || !wolf.isTame()) { return; }
        clearIfArmored(wolf);
        LivingEntity target = wolf.getTarget();
        if (target != null && refuse(wolf, target)) {
            wolf.setTarget(null);
            wolf.setAggressive(false);
            wolf.getNavigation().stop();
        }
    }

    public static boolean hasRetreat(Wolf wolf) {
        if (!(wolf.level() instanceof ServerLevel) || !wolf.isTame()) { return false; }
        ItemStack armor = wolf.getBodyArmorItem();
        if (armor.isEmpty()) {
            return wolf.getPersistentData().contains(BROKEN) && EnchantmentLimits.enabled(ModEnchantments.RETREAT);
        }
        return armor.is(Items.WOLF_ARMOR) && EnchantmentLimits.itemLevel(wolf.level(), ModEnchantments.RETREAT, armor) > 0;
    }

    /** Replacement armor can break before the next AI tick ever sees it. */
    public static boolean beforeDamage(Wolf wolf) {
        if (!(wolf.level() instanceof ServerLevel) || !wolf.isTame()) { return false; }
        clearIfArmored(wolf);
        return hasRetreat(wolf);
    }

    private static boolean retreating(Wolf wolf) {
        ItemStack armor = wolf.getBodyArmorItem();
        return (armor.isEmpty() || (armor.getMaxDamage() - armor.getDamageValue()) * 4L <= armor.getMaxDamage())
            && hasRetreat(wolf);
    }

    /** Only a hit can leave a broken-armor marker. Shearing intact armor ends Retreat normally. */
    public static void afterDamage(Wolf wolf, boolean orderedToSit) {
        if (wolf.getBodyArmorItem().isEmpty()) {
            wolf.getPersistentData().putBoolean(BROKEN, true);
        }
        if (!retreating(wolf)) { return; }
        if (orderedToSit) {
            wolf.setOrderedToSit(true);
        }
        beforeAi(wolf);
    }

    public static void addGoals(Wolf wolf) {
        // Below floating, environmental panic and sitting, above pursuit and wandering.
        wolf.goalSelector.addGoal(3, new ReturnToOwner(wolf));
    }

    /** Reuse vanilla pathfinding, teleport safety and restrictions on leashed, seated or riding pets. */
    private static final class ReturnToOwner extends FollowOwnerGoal {
        private final Wolf wolf;
        private LivingEntity owner;

        ReturnToOwner(Wolf wolf) {
            super(wolf, 1.0, 3.0F, 2.0F);
            this.wolf = wolf;
        }

        @Override
        public boolean canUse() {
            if (!wolf.isTame() || !retreating(wolf)) { return false; }
            LivingEntity current = wolf.getOwner();
            if (current == null || !current.isAlive() || current.level() != wolf.level() || !super.canUse()) {
                return false;
            }
            owner = current;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return owner != null && owner == wolf.getOwner() && owner.isAlive() && owner.level() == wolf.level()
                && retreating(wolf) && super.canContinueToUse();
        }

        @Override
        public void stop() {
            super.stop();
            owner = null;
        }
    }
}
