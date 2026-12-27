package com.cyberday1.neoenchants.test.neoforge;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.client.BookModels;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
//? if >=1.21.11 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
//?}

/** Compare the actual inventory sprites after Minecraft renders them, including the fallback cases. */
final class BookPreviewTest extends Screen {
    private record Pair(String label, ItemStack left, ItemStack right) {}
    private final List<Pair> pairs = new ArrayList<>();
    private final CompletableFuture<Void> checked = new CompletableFuture<>();
    private int frames;
    private boolean requested;

    BookPreviewTest() {
        super(Component.literal("NeoEnchants"));
        var level = Minecraft.getInstance().player.level();
        for (var key : ModEnchantments.ALL) {
            var enchantment = Mc.enchantment(level, key).orElseThrow();
            var first = book(enchantment, 1);
            var last = book(enchantment, enchantment.value().getMaxLevel());
            expectModel(first, RegistryIds.path(key));
            expectModel(last, RegistryIds.path(key));
            pairs.add(new Pair(enchantment.value().description().getString(), first, last));
        }

        var sharpness = Mc.enchantment(level, Enchantments.SHARPNESS).orElseThrow();
        var vein = Mc.enchantment(level, ModEnchantments.VEIN_MINE).orElseThrow();
        var mixed = book(vein, 1);
        mixed.enchant(sharpness, 1);
        var multiple = book(vein, 1);
        multiple.enchant(Mc.enchantment(level, ModEnchantments.LUMBERJACK).orElseThrow(), 1);
        var custom = book(vein, 1);
        //? if >=1.21.11 {
        /*custom.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(1f), List.of(), List.of(), List.of()));
        var override = book(vein, 1);
        override.set(DataComponents.ITEM_MODEL, RegistryIds.modId("book/lumberjack"));
        expectModel(override, null);
        *///?} else {
        custom.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
        //?}
        fallback("Vanilla + Neo", book(sharpness, 1), mixed);
        fallback("Neo + Neo", book(sharpness, 1), multiple);
        fallback("Custom data", book(sharpness, 1), custom);
    }

    private static ItemStack book(Holder<Enchantment> enchantment, int level) {
        var stack = new ItemStack(Items.ENCHANTED_BOOK);
        stack.enchant(enchantment, level);
        // The animated glint would make identical book textures appear different.
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        return stack;
    }

    private void fallback(String label, ItemStack vanilla, ItemStack other) {
        expectModel(vanilla, null);
        expectModel(other, null);
        pairs.add(new Pair(label, vanilla, other));
    }

    private static void expectModel(ItemStack stack, String expected) {
        String actual = BookModels.path(stack);
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError("Expected book model " + expected + ", got " + actual);
        }
    }

    void open() {
        // First-join notifications can slide across the books as the screenshot is taken.
        var client = Minecraft.getInstance();
        //? if >=26.2 {
        /*client.gui.toastManager().clear();
        client.gui.setScreen(this);
        *///?} else if >=1.21.11 {
        /*client.getToastManager().clear();
        client.setScreen(this);
        *///?} else {
        client.getToasts().clear();
        client.setScreen(this);
        //?}
    }

    private int x(int index) { return (width - 420) / 2 + 7 + (index % 3) * 140; }
    private int y(int index) { return (height - 240) / 2 + 24 + (index / 3) * 23; }

    @Override
    //? if >=26.4 {
    /*public void extractRenderState(GuiGraphicsExtractor gui) {
    *///?} else if >=1.21.11 {
    /*public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
    *///?} else {
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
    //?}
        gui.fill(0, 0, width, height, 0xff101421);
        String heading = "NeoEnchants   /   Level I and maximum level";
        //? if >=1.21.11 {
        /*gui.centeredText(font, heading, width / 2, y(0) - 17, 0xffffcc75);
        *///?} else {
        gui.drawCenteredString(font, heading, width / 2, y(0) - 17, 0xffffcc75);
        //?}
        for (int i = 0; i < pairs.size(); i++) {
            var pair = pairs.get(i);
            int x = x(i), y = y(i);
            int color = i < ModEnchantments.ALL.size() ? 0xffe3edff : 0xffa0abc4;
            gui.fill(x - 4, y - 3, x + 132, y + 19, 0xff1d253b);
            //? if >=1.21.11 {
            /*gui.item(pair.left(), x, y);
            gui.item(pair.right(), x + 21, y);
            gui.text(font, pair.label(), x + 43, y + 4, color);
            *///?} else {
            gui.renderItem(pair.left(), x, y);
            gui.renderItem(pair.right(), x + 21, y);
            gui.drawString(font, pair.label(), x + 43, y + 4, color);
            //?}
        }
        frames++;
    }

    void capture() {
        // Allow buffered renderers to present the full screen before sampling it.
        if (frames < 4 || requested) { return; }
        requested = true;
        var client = Minecraft.getInstance();
        //? if >=26.2 {
        /*Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), this::verify);
        *///?} else if >=1.21.11 {
        /*Screenshot.takeScreenshot(client.getMainRenderTarget(), this::verify);
        *///?} else {
        verify(Screenshot.takeScreenshot(client.getMainRenderTarget()));
        //?}
    }

    private void verify(NativeImage frame) {
        try (frame) {
            frame.writeToFile(Path.of("books.png"));
            var seen = new HashSet<IntBuffer>();
            int count = ModEnchantments.ALL.size();
            var vanilla = sprite(frame, x(count), y(count));
            seen.add(vanilla);
            for (int i = 0; i < pairs.size(); i++) {
                var left = sprite(frame, x(i), y(i));
                var right = sprite(frame, x(i) + 21, y(i));
                if (!left.equals(right) || (i < count ? !seen.add(left) : !left.equals(vanilla))) {
                    throw new AssertionError("Wrong or duplicate book texture for " + pairs.get(i).label());
                }
            }
            LogUtils.getLogger().info("NEOENCHANTS_BOOK_PASS {} distinct books at first and maximum level, vanilla and mixed fallbacks", count);
            checked.complete(null);
        } catch (IOException | RuntimeException | AssertionError failure) {
            checked.completeExceptionally(failure);
        }
    }

    private IntBuffer sprite(NativeImage frame, int left, int top) {
        int scale = (int) Minecraft.getInstance().getWindow().getGuiScale();
        var pixels = IntBuffer.allocate(16 * 16 * scale * scale);
        for (int y = top * scale; y < (top + 16) * scale; y++) {
            for (int x = left * scale; x < (left + 16) * scale; x++) {
                //? if >=1.21.11 {
                /*pixels.put(frame.getPixel(x, y));
                *///?} else {
                pixels.put(frame.getPixelRGBA(x, y));
                //?}
            }
        }
        return pixels.flip();
    }

    boolean complete() {
        if (!checked.isDone()) { return false; }
        checked.join();
        return true;
    }
}
