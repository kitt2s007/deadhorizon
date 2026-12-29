package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;

/** With a teammate online, death first puts a player on the ground for 45 seconds. */
public final class Downed {
    public static final int TIME = 900, REVIVE = 100, PER_DAY = 3;
    private static final String LEFT = "dhDown", PROGRESS = "dhRevive", COUNT = "dhDownCount", DAY = "dhDownDay";

    private Downed() {}

    public static int left(ServerPlayer p) {
        return p.getPersistentData().getInt(LEFT);
    }

    public static int progress(ServerPlayer p) {
        return p.getPersistentData().getInt(PROGRESS);
    }

    public static boolean is(ServerPlayer p) {
        return left(p) > 0;
    }

    /** @return true if the player goes down instead of dying */
    public static boolean tryDown(ServerPlayer p) {
        if (is(p)) return false;
        ServerPlayer mate = null;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p && o.isAlive() && !is(o) && !o.isSpectator() && o.level() == p.level()) mate = o;
        if (mate == null) return false;
        CompoundTag t = p.getPersistentData();
        int day = WaveManager.day(p.serverLevel());
        if (t.getInt(DAY) != day) t.putInt(COUNT, 0);
        if (t.getInt(COUNT) >= PER_DAY) return false;
        t.putInt(DAY, day);
        t.putInt(COUNT, t.getInt(COUNT) + 1);
        WorldData.get(p.serverLevel()).stat(p, "downs", 1);
        t.putInt(LEFT, TIME);
        t.putInt(PROGRESS, 0);
        p.setHealth(2F);
        p.clearFire();
        p.stopUsingItem();
        p.setForcedPose(Pose.SWIMMING);
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.deadhorizon.downed", p.getGameProfile().getName()).withStyle(ChatFormatting.RED), false);
        p.level().playSound(null, p.blockPosition(), ModSounds.get("heartbeat"), SoundSource.PLAYERS, 2F, 0.8F);
        Net.sendState(p);
        return true;
    }

    public static void tick(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        int left = t.getInt(LEFT);
        if (left <= 0) return;
        if (!p.isAlive()) {
            clear(p);
            return;
        }
        ServerPlayer helper = null, standing = null;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o == p || !o.isAlive() || is(o)) continue;
            standing = o;
            if (o.level() == p.level() && o.distanceTo(p) < 2.8 && o.isShiftKeyDown()) helper = o;
        }
        int progress = t.getInt(PROGRESS);
        progress = helper != null ? progress + 1 : Math.max(0, progress - 2);
        t.putInt(PROGRESS, progress);
        if (helper != null && progress % 10 == 0) p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.6, p.getZ(), 3, 0.4, 0.3, 0.4, 0);
        if (progress >= REVIVE) {
            if (helper != null) WorldData.get(p.serverLevel()).stat(helper, "revives", 1);
            clear(p);
            p.setHealth(8F);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 2, false, false, true));
            p.server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.deadhorizon.revived", p.getGameProfile().getName()).withStyle(ChatFormatting.GREEN), false);
            Net.sendState(p);
            return;
        }
        if (helper == null) t.putInt(LEFT, --left);
        p.setForcedPose(Pose.SWIMMING);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 5, false, false, false));
        if (left <= 0 || standing == null) {
            clear(p);
            p.getPersistentData().putInt(DAY, WaveManager.day(p.serverLevel()));
            p.getPersistentData().putInt(COUNT, PER_DAY); // no second chance from this death
            p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
        }
    }

    public static void clear(ServerPlayer p) {
        p.getPersistentData().putInt(LEFT, 0);
        p.getPersistentData().putInt(PROGRESS, 0);
        p.setForcedPose(null);
    }
}
