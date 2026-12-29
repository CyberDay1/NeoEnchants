package com.cyberday1.neoenchants.client;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.item.component.TooltipDisplay;
*///?} else {
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
//?}

/** Selects a cover at render time without changing the book's components or glint. */
public final class BookModels {
    private static final Set<ResourceKey<Enchantment>> SUPPORTED = Set.copyOf(ModEnchantments.ALL);
    private static volatile boolean vanillaModel;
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
        // The baking callback runs on a worker thread. Check the winning resources after each reload
        // on the client thread, before any of the new models are displayed.
        modBus.addListener((ModelEvent.BakingCompleted event) -> {
            //? if >=1.21.11 {
            /*vanillaModel = vanilla("items/enchanted_book.json") && vanilla("models/item/enchanted_book.json");
            *///?} else {
            vanillaModel = vanilla("models/item/enchanted_book.json");
            //?}
        });
    }

    private static boolean vanilla(String path) {
        //? if >=1.21.11 {
        /*var id = Identifier.withDefaultNamespace(path);
        *///?} else {
        var id = ResourceLocation.withDefaultNamespace(path);
        //?}
        return Minecraft.getInstance().getResourceManager().getResource(id)
            .filter(resource -> resource.sourcePackId().equals("vanilla")).isPresent();
    }

    /** Only a single, known stored enchantment identifies an unambiguous cover. */
    public static @Nullable String path(ItemStack stack) {
        if (!vanillaModel || !OutlineSetting.bookCovers() || stack.getItem() != Items.ENCHANTED_BOOK
            || stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
            return null;
        }
        var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null || stored.size() != 1) return null;
        //? if >=1.21.11 {
        /*if (!BOOK.equals(stack.get(DataComponents.ITEM_MODEL))) return null;
        var display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (!display.shows(DataComponents.STORED_ENCHANTMENTS)) return null;
        *///?} else {
        // 1.21.1 exposes no visibility getter. Its value equality includes showInTooltip.
        if (stack.has(DataComponents.HIDE_TOOLTIP) || !stored.equals(stored.withTooltip(true))) return null;
        //?}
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
