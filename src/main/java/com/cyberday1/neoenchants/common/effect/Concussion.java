package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.monster.spider.Spider;
*///?} else {
import net.minecraft.world.entity.monster.Spider;
//?}
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A short pause in hostile AI, independent of potion effects, knockback and the mob's NoAI flag. */
public final class Concussion {
    private static final double RADIUS = 3.5;

    public interface Staggered {
        void neoenchants$staggerUntil(long tick);
        boolean neoenchants$staggered();
    }

    private Concussion() {}

    public static void smash(ItemStack mace, LivingEntity victim, LivingEntity attacker) {
        if (!(attacker instanceof ServerPlayer player) || !LoaderHooks.isRealPlayer(player)) { return; }
        ServerLevel level = Mc.serverLevel(player);
        int rank = EnchantmentLimits.itemLevel(level, ModEnchantments.CONCUSSION, mace);
        if (rank == 0) { return; }
        long until = level.getGameTime() + (rank == 1 ? 10 : 20);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(RADIUS))) {
            if (victim.distanceToSqr(mob) > RADIUS * RADIUS || !hostile(player, mob)) { continue; }
            ((Staggered) mob).neoenchants$staggerUntil(until);
            mob.stopUsingItem();
            mob.getNavigation().stop();
            mob.setXxa(0);
            mob.setYya(0);
            mob.setZza(0);
            mob.setJumping(false);
            if (mob instanceof Creeper creeper && !creeper.isIgnited()) {
                creeper.setSwellDir(-1);
            }
            level.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 4, 0.2, 0.05, 0.2, 0.01);
        }
    }

    private static boolean hostile(ServerPlayer player, Mob mob) {
        if (!(mob instanceof Enemy) || !mob.isAlive() || mob.isRemoved() || mob.isNoAi() || mob.isSpectator()
            || mob instanceof TamableAnimal || mob instanceof Warden || mob.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
            || player.isAlliedTo(mob) || mob.isAlliedTo(player)) {
            return false;
        }
        if (mob instanceof NeutralMob || mob instanceof Piglin || mob instanceof Spider) {
            return mob.getTarget() != null || mob.isAggressive();
        }
        return true;
    }

    /** Contact attacks (e.g. slimes) can also happen outside serverAiStep. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (source.getDirectEntity() instanceof Staggered mob && mob.neoenchants$staggered()
            && (source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) {
            event.setCanceled(true);
        }
    }
}
