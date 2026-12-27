package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}

/** Apply pack restrictions after merging data packs, before resolving tag references and syncing clients. */
@Mixin(TagLoader.class)
public abstract class EnchantmentTagsMixin {
    @Shadow @Final private String directory;

    @Inject(method = "load", at = @At("RETURN"))
    private void neoenchants$policy(
        //? if >=1.21.11 {
        /*CallbackInfoReturnable<Map<Identifier, List<TagLoader.EntryWithSource>>> callback
        *///?} else {
        CallbackInfoReturnable<Map<ResourceLocation, List<TagLoader.EntryWithSource>>> callback
        //?}
    ) {
        if (!"tags/enchantment".equals(directory)) { return; }
        var tags = callback.getReturnValue();
        // These tags are reserved to mirror this server's caps with vanilla registry synchronization.
        for (int i = 0; i <= 10; i++) {
            tags.remove(RegistryIds.modId("limit/" + i));
        }
        EnchantmentLimits.freeze().forEach((name, rule) -> {
            TagEntry entry = TagEntry.optionalElement(RegistryIds.modId(name));
            tags.computeIfAbsent(RegistryIds.modId("limit/" + rule.maxLevel()), unused -> new ArrayList<>())
                .add(new TagLoader.EntryWithSource(entry, NeoEnchants.MOD_ID));
            if (rule.enabled()) { return; }
            for (var pool : List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.TRADEABLE, EnchantmentTags.ON_RANDOM_LOOT)) {
                var values = tags.get(pool.location());
                if (values != null) {
                    values.add(new TagLoader.EntryWithSource(entry, NeoEnchants.MOD_ID, true));
                }
            }
        });
    }
}
