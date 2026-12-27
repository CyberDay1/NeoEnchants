package com.cyberday1.neoenchants.adapter;

import com.cyberday1.neoenchants.NeoEnchants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}

/** Version-specific registry names used before the enchantment policy is initialized. */
public final class RegistryIds {
    private RegistryIds() {}

    public static ResourceKey<Enchantment> enchantmentKey(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, modId(path));
    }

    public static <T> TagKey<T> tag(ResourceKey<? extends net.minecraft.core.Registry<T>> registry, String namespace, String path) {
        //? if >=1.21.11 {
        /*return TagKey.create(registry, Identifier.fromNamespaceAndPath(namespace, path));
        *///?} else {
        return TagKey.create(registry, ResourceLocation.fromNamespaceAndPath(namespace, path));
        //?}
    }

    //? if >=1.21.11 {
    /*public static Identifier modId(String path) {
        return Identifier.fromNamespaceAndPath(NeoEnchants.MOD_ID, path);
    }
    *///?} else {
    public static ResourceLocation modId(String path) {
        return ResourceLocation.fromNamespaceAndPath(NeoEnchants.MOD_ID, path);
    }
    //?}

    public static String path(ResourceKey<?> key) {
        //? if >=1.21.11 {
        /*return key.identifier().getPath();
        *///?} else {
        return key.location().getPath();
        //?}
    }

    /** "namespace:path". Same source; ResourceLocation vs Identifier return type. */
    public static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
