package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.npc.villager.Villager;
*///?} else {
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.Villager;
//?}
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Confirm a real shield block before protecting anyone else hit by the same explosion. */
public final class Bulwark {
    private static final ThreadLocal<Bulwark> ACTIVE = new ThreadLocal<>();
    private final Explosion explosion;
    private final DamageSource source;
    private final List<Cover> shields = new ArrayList<>();

    private Bulwark(Explosion explosion, DamageSource source) {
        this.explosion = explosion;
        this.source = source;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Bulwark::order);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Bulwark::block);
        NeoForge.EVENT_BUS.addListener(Bulwark::protect);
    }

    public static void during(Explosion explosion, DamageSource source, Runnable damage) {
        Bulwark previous = ACTIVE.get();
        try {
            ACTIVE.set(new Bulwark(explosion, source));
            damage.run();
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }

    private static int rank(ServerPlayer player) {
        if (!player.isBlocking() || !player.getUseItem().is(Items.SHIELD) || !LoaderHooks.isRealPlayer(player)) {
            return 0;
        }
        return EnchantmentLimits.itemLevel(player.level(), ModEnchantments.BULWARK, player.getUseItem());
    }

    /** Resolve the nearest active shields first. All other entities keep their relative order. */
    private static void order(ExplosionEvent.Detonate event) {
        Bulwark blast = ACTIVE.get();
        if (blast == null || blast.explosion != event.getExplosion() || !blast.source.is(DamageTypeTags.IS_EXPLOSION)) {
            return;
        }
        var distances = new IdentityHashMap<Entity, Double>();
        Vec3 center = blast.explosion.center();
        List<Entity> targets = event.getAffectedEntities();
        for (Entity target : targets) {
            if (target instanceof ServerPlayer player && rank(player) > 0) {
                distances.put(player, player.distanceToSqr(center));
            }
        }
        if (!distances.isEmpty()) {
            targets.sort(Comparator.comparingDouble(e -> distances.getOrDefault(e, Double.POSITIVE_INFINITY)));
        }
    }

    private static void block(LivingShieldBlockEvent event) {
        Bulwark blast = ACTIVE.get();
        if (blast == null || event.getDamageSource() != blast.source || !blast.source.is(DamageTypeTags.IS_EXPLOSION)
            || !event.getOriginalBlock() || event.getOriginalBlockedDamage() <= 0 || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int rank = rank(player);
        if (rank == 0) { return; }
        Vec3 origin = player.position();
        Vec3 away = origin.subtract(blast.explosion.center()).normalize();
        // The container records what was actually blocked after every listener has had its say.
        blast.shields.add(new Cover(player, origin, away, rank, event.getDamageContainer()));
    }

    /** Apply the strongest cover after vanilla blocking, armor and magic, before absorption. */
    private static void protect(LivingDamageEvent.Pre event) {
        float damage = event.getNewDamage();
        float covered = coveredDamage(event.getEntity(), event.getSource(), damage);
        if (covered < damage) { event.setNewDamage(covered); }
    }

    /** Wolf armor absorbs damage in a separate branch that skips LivingDamageEvent.Pre. */
    public static float coveredDamage(LivingEntity target, DamageSource source, float damage) {
        Bulwark blast = ACTIVE.get();
        if (blast == null || source != blast.source || damage <= 0) { return damage; }
        int best = 0;
        for (Cover shield : blast.shields) {
            if (shield.rank > best && shield.covers(target)) {
                best = shield.rank;
            }
        }
        return best == 0 ? damage : damage * (best == 1 ? 0.5F : 0.25F);
    }

    private record Cover(ServerPlayer guard, Vec3 origin, Vec3 away, int rank, DamageContainer hit) {
        boolean covers(LivingEntity target) {
            if (target == guard || hit.getBlockedDamage() <= 0 || target.level() != guard.level()) {
                return false;
            }
            Vec3 offset = target.position().subtract(origin);
            double along = offset.dot(away);
            // Ranks III and IV extend the same 30-degree half-angle without stacking mitigation.
            int reach = Math.clamp(rank + 1, 3, 5);
            double distanceSqr = offset.lengthSqr();
            if (along <= 0 || distanceSqr > reach * reach || along * along < 0.75 * distanceSqr) {
                return false;
            }
            if (target instanceof Villager) { return true; }
            if (target instanceof ServerPlayer player) { return friendly(player); }
            boolean tamed = target instanceof TamableAnimal pet && pet.isTame()
                || target instanceof AbstractHorse mount && mount.isTamed();
            return tamed && target instanceof OwnableEntity owned && owned.getOwner() instanceof ServerPlayer owner && friendly(owner);
        }

        private boolean friendly(ServerPlayer player) {
            return LoaderHooks.isRealPlayer(player) && (guard == player || guard.isAlliedTo(player)
                || (guard.getTeam() == null && player.getTeam() == null));
        }
    }
}
