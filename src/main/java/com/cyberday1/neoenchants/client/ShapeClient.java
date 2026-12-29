package com.cyberday1.neoenchants.client;

import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.Tunnels;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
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
import net.neoforged.neoforge.client.GlStateBackup;
//?}

/** Client rendering of the shape the server selected. */
public final class ShapeClient {
    private static final int LINE = 0xE6FFFFFF;
    /** Parts behind other blocks. */
    private static final int HIDDEN = 0x59FFFFFF;
    private static final int BORDER = 0xFF001820;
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
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.gameMode == null || client.getCameraEntity() != player || player.isShiftKeyDown()
            || !(target instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }
        // Modern extraction runs before the renderer decides whether the block outline is visible.
        //? if >=26.2 {
        /*if (client.gui.hud.isHidden()) { return List.of(); }
        *///?} else {
        if (client.options.hideGui) { return List.of(); }
        //?}
        StoneShape shape = ShapePreview.current();
        int level = shape == StoneShape.OFF ? 0 : ShapeSetting.veinLevel(player);
        if (level <= 0) { return List.of(); }
        BlockPos origin = hit.getBlockPos();
        GameType mode = client.gameMode.getPlayerMode();
        if (player.blockActionRestricted(player.level(), origin, mode)) { return List.of(); }
        BlockState state = player.level().getBlockState(origin);
        List<BlockPos> plan = Tunnels.plan(player, player.level(), origin, state, shape, level, hit.getDirection());
        if (plan.isEmpty()) { return List.of(); }
        // Recheck the world and tool every frame. Only reuse geometry for identical block positions.
        if (previous != null && previous.origin.equals(origin) && previous.plan.equals(plan)) {
            return previous.lines;
        }
        Set<BlockPos> blocks = new HashSet<>(plan);
        blocks.add(origin);
        List<Line> lines = lines(Tunnels.outline(blocks));
        previous = new Preview(origin.immutable(), plan, lines);
        return lines;
    }

    /** Emit a continuous edge once, stopping at every gap. A solid rectangular cut needs twelve lines. */
    private static List<Line> lines(Set<Tunnels.Edge> edges) {
        List<Line> lines = new ArrayList<>();
        for (var edge : edges) {
            var axis = edge.axis();
            if (edges.contains(new Tunnels.Edge(edge.pos().relative(axis, -1), axis))) { continue; }
            BlockPos end = edge.pos().relative(axis, 1);
            while (edges.contains(new Tunnels.Edge(end, axis))) { end = end.relative(axis, 1); }
            lines.add(new Line(Vec3.atLowerCornerOf(edge.pos()), Vec3.atLowerCornerOf(end)));
        }
        return lines;
    }

    //? if >=1.21.11 {
    /*// Call while the frame is being extracted: that is when gizmos are collected.
    public static void drawPreview(HitResult target) {
        boolean contrast = OutlineSetting.highContrast();
        List<Line> edges = preview(target);
        // Gizmos group by opacity. Keep the border and core opaque and in this order in both transparency modes.
        if (contrast) {
            for (Line line : edges) { Gizmos.line(line.start, line.end, BORDER, 5); }
        }
        for (Line line : edges) {
            Gizmos.line(line.start, line.end, contrast ? BRIGHT : LINE, contrast ? 3 : 2);
            Gizmos.line(line.start, line.end, contrast ? FAINT : HIDDEN, 2).setAlwaysOnTop();
        }
    }
    *///?} else {
    public static void drawPreview(HitResult target, PoseStack pose, Vec3 camera) {
        List<Line> edges = preview(target);
        if (edges.isEmpty()) { return; }
        var previousState = new GlStateBackup();
        RenderSystem.backupGlState(previousState);
        var shader = RenderSystem.getShader();
        float width = RenderSystem.getShaderLineWidth();
        try {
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
        } finally {
            RenderSystem.setShader(() -> shader);
            RenderSystem.lineWidth(width);
            RenderSystem.restoreGlState(previousState);
        }
    }

    private static void draw(List<Line> edges, PoseStack pose, Vec3 camera, int argb) {
        PoseStack.Pose last = pose.last();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (Line line : edges) {
            Vec3 a = line.start;
            Vec3 b = line.end;
            float nx = (float) Math.signum(b.x - a.x);
            float ny = (float) Math.signum(b.y - a.y);
            float nz = (float) Math.signum(b.z - a.z);
            buf.addVertex(last, (float) (a.x - camera.x), (float) (a.y - camera.y), (float) (a.z - camera.z))
                .setColor(argb).setNormal(last, nx, ny, nz);
            buf.addVertex(last, (float) (b.x - camera.x), (float) (b.y - camera.y), (float) (b.z - camera.z))
                .setColor(argb).setNormal(last, nx, ny, nz);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }
    //?}
}
