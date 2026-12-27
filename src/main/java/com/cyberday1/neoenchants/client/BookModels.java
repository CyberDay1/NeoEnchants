package com.cyberday1.neoenchants.client;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.jetbrains.annotations.Nullable;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
//?}

/** Selects a cover at render time without changing the book's components or glint. */
public final class BookModels {
    private static final Set<ResourceKey<Enchantment>> SUPPORTED = Set.copyOf(ModEnchantments.ALL);
    //? if >=1.21.11 {
    /*private static final Identifier BOOK = Identifier.withDefaultNamespace("enchanted_book");
    *///?}

    private BookModels() {}

    public static void register(IEventBus modBus) {
        //? if <1.21.11 {
        modBus.addListener((ModelEvent.RegisterAdditional event) -> {
            for (var key : SUPPORTED) event.register(modelId(RegistryIds.path(key)));
        });
        //?}
        modBus.addListener(BookModels::bake);
    }

    /** Only a single, known stored enchantment identifies an unambiguous cover. */
    public static @Nullable String path(ItemStack stack) {
        if (stack.getItem() != Items.ENCHANTED_BOOK || stack.get(DataComponents.CUSTOM_MODEL_DATA) != null) {
            return null;
        }
        //? if >=1.21.11 {
        /*if (!BOOK.equals(stack.get(DataComponents.ITEM_MODEL))) return null;
        *///?}
        var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null || stored.size() != 1) return null;
        var key = stored.keySet().iterator().next().unwrapKey().orElse(null);
        return key != null && SUPPORTED.contains(key) ? RegistryIds.path(key) : null;
    }

    //? if >=1.21.11 {
    /*private static void bake(ModelEvent.ModifyBakingResult event) {
        var result = event.getBakingResult();
        var models = result.itemStackModels();
        // Leave conditional resource-pack models and other mods' selectors in place.
        if (!(models.get(BOOK) instanceof CuboidItemModelWrapper original)) return;
        Map<String, ItemModel> covers = new HashMap<>();
        for (var key : SUPPORTED) {
            String name = RegistryIds.path(key);
            var model = models.get(RegistryIds.modId("book/" + name));
            if (model != null && model != result.missingModels().item()) covers.put(name, model);
        }
        models.put(BOOK, (output, stack, resolver, display, level, owner, seed) ->
            covers.getOrDefault(path(stack), original).update(output, stack, resolver, display, level, owner, seed));
    }
    *///?} else {
    private static ModelResourceLocation modelId(String name) {
        return ModelResourceLocation.standalone(RegistryIds.modId("item/book/" + name));
    }

    private static void bake(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var book = ModelResourceLocation.vanilla("enchanted_book", ModelResourceLocation.INVENTORY_VARIANT);
        var original = models.get(book);
        if (original == null || original.isCustomRenderer()) return;
        Map<String, BakedModel> covers = new HashMap<>();
        for (var key : SUPPORTED) {
            String name = RegistryIds.path(key);
            var model = models.get(modelId(name));
            if (model != null && model != models.get(ModelBakery.MISSING_MODEL_VARIANT)) covers.put(name, model);
        }
        var overrides = new ItemOverrides() {
            @Override
            public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                                @Nullable LivingEntity owner, int seed) {
                var resolved = original.getOverrides().resolve(original, stack, level, owner, seed);
                if (resolved != original) return resolved;
                return covers.getOrDefault(path(stack), original);
            }
        };
        models.put(book, new BakedModelWrapper<>(original) {
            @Override
            public ItemOverrides getOverrides() {
                return overrides;
            }
        });
    }
    //?}
}
