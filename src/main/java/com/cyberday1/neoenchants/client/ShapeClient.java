package com.cyberday1.neoenchants.client;

import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.Tunnels;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
/*import net.minecraft.gizmos.Gizmos;
*///?} else {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
//?}

/** Client rendering of the shape the server selected. */
public final class ShapeClient {
    private static final int LINE = 0xE6FFFFFF;
    /** Parts behind other blocks. */
    private static final int HIDDEN = 0x59FFFFFF;
    private static final int BORDER = 0xD0001820;
    private static final int BRIGHT = 0xFF50FFEA;
    private static final int FAINT = 0x8840EAD8;

    private record Line(Vec3 start, Vec3 end) {}
    private record Preview(BlockPos origin, List<BlockPos> plan, List<Line> lines) {}
    private static Preview previous;

    private ShapeClient() {}

    public static void disconnect() {
        previous = null;
        ShapePreview.reset();
    }

    /** Possible extent of the break. Unbreaking rolls and protection checks happen on the server. */
    private static List<Line> preview(HitResult target) {
        if (!OutlineSetting.on()) { return List.of(); }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isShiftKeyDown() || !(target instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }
        StoneShape shape = ShapePreview.current();
        int level = shape == StoneShape.OFF ? 0 : ShapeSetting.veinLevel(player);
        if (level <= 0) { return List.of(); }
        BlockPos origin = hit.getBlockPos();
        BlockState state = player.level().getBlockState(origin);
        List<BlockPos> plan = Tunnels.plan(player, player.level(), origin, state, shape, level);
        if (plan.isEmpty()) { return List.of(); }
        // Recheck the world and tool every frame. Only reuse geometry for identical block positions.
        if (previous != null && previous.origin.equals(origin) && previous.plan.equals(plan)) {
            return previous.lines;
        }
        Set<BlockPos> blocks = new HashSet<>(plan);
        blocks.add(origin);
        List<Line> lines = Tunnels.outline(blocks).stream().map(e -> new Line(
            Vec3.atLowerCornerOf(e.pos()), Vec3.atLowerCornerOf(e.pos().relative(e.axis(), 1)))).toList();
        previous = new Preview(origin.immutable(), plan, lines);
        return lines;
    }

    //? if >=1.21.11 {
    /*// Call while the frame is being extracted: that is when gizmos are collected.
    public static void drawPreview(HitResult target) {
        boolean contrast = OutlineSetting.highContrast();
        for (Line line : preview(target)) {
            if (contrast) { Gizmos.line(line.start, line.end, BORDER, 5); }
            Gizmos.line(line.start, line.end, contrast ? BRIGHT : LINE, contrast ? 3 : 2);
            Gizmos.line(line.start, line.end, contrast ? FAINT : HIDDEN, 2).setAlwaysOnTop();
        }
    }
    *///?} else {
    public static void drawPreview(HitResult target, PoseStack pose, Vec3 camera) {
        List<Line> edges = preview(target);
        if (edges.isEmpty()) { return; }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.lineWidth(2);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.disableDepthTest();
        boolean contrast = OutlineSetting.highContrast();
        draw(edges, pose, camera, contrast ? FAINT : HIDDEN);
        RenderSystem.enableDepthTest();
        if (contrast) {
            RenderSystem.lineWidth(5);
            draw(edges, pose, camera, BORDER);
            RenderSystem.lineWidth(3);
        }
        draw(edges, pose, camera, contrast ? BRIGHT : LINE);
        RenderSystem.lineWidth(1);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void draw(List<Line> edges, PoseStack pose, Vec3 camera, int argb) {
        PoseStack.Pose last = pose.last();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (Line line : edges) {
            Vec3 a = line.start;
            Vec3 b = line.end;
            float nx = (float) (b.x - a.x);
            float ny = (float) (b.y - a.y);
            float nz = (float) (b.z - a.z);
            buf.addVertex(last, (float) (a.x - camera.x), (float) (a.y - camera.y), (float) (a.z - camera.z))
                .setColor(argb).setNormal(last, nx, ny, nz);
            buf.addVertex(last, (float) (b.x - camera.x), (float) (b.y - camera.y), (float) (b.z - camera.z))
                .setColor(argb).setNormal(last, nx, ny, nz);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }
    //?}
}
