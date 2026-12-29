package com.deadhorizon.client;

import com.deadhorizon.GearItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Flashlight beam made of light blocks that exist only on this computer, so the server and the save are untouched. */
final class Torch {
    private static Set<BlockPos> lit = new HashSet<>();
    private static ClientLevel world;

    private Torch() {}

    static void clear() {
        lit.clear();
        world = null;
    }

    private static boolean shining(Player p, boolean self) {
        if (GearItems.Flashlight.on(p.getMainHandItem()) || GearItems.Flashlight.on(p.getOffhandItem())) return true;
        if (self) for (ItemStack s : p.getInventory().items) if (GearItems.Flashlight.on(s)) return true;
        return false;
    }

    static void tick(int clock) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            lit.clear();
            world = mc.level;
        }
        if (world == null || clock % 2 != 0) return;
        Set<BlockPos> want = new HashSet<>();
        for (Player p : world.players()) {
            if (p.isSpectator() || p.distanceTo(mc.player) > 40 || !shining(p, p == mc.player)) continue;
            Vec3 from = p.getEyePosition(), dir = p.getLookAngle();
            double far = world.clip(new ClipContext(from, from.add(dir.scale(16)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getLocation().distanceTo(from);
            for (double d : new double[]{Math.max(0.5, far - 0.7), far * 0.5}) want.add(BlockPos.containing(from.add(dir.scale(d))));
        }
        for (com.deadhorizon.Motorbike m : world.getEntitiesOfClass(com.deadhorizon.Motorbike.class, mc.player.getBoundingBox().inflate(40), x -> x.isVehicle() && x.fuel() > 0)) {
            Vec3 from = m.position().add(0, 1.1, 0), dir = Vec3.directionFromRotation(4, m.getYRot());
            double far = world.clip(new ClipContext(from, from.add(dir.scale(14)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, m)).getLocation().distanceTo(from);
            for (double d : new double[]{Math.max(0.5, far - 0.7), far * 0.45}) want.add(BlockPos.containing(from.add(dir.scale(d))));
        }
        if (want.equals(lit)) return;
        for (BlockPos p : lit) if (!want.contains(p) && world.getBlockState(p).is(Blocks.LIGHT)) world.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        Set<BlockPos> now = new HashSet<>();
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
        for (BlockPos p : want) {
            boolean mine = lit.contains(p) && world.getBlockState(p).is(Blocks.LIGHT);
            if (!mine && !world.getBlockState(p).isAir()) continue;
            if (!mine) world.setBlock(p, light, 2 | 16);
            now.add(p);
        }
        lit = now;
    }
}
