package com.deadhorizon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** 20 minutes from bite to turning: 10 + 6 + 4. State lives in the player's persistent data. */
public final class Infection {
    public static final int TOTAL = 24000;
    private static final String LEFT = "dhInfection", PAUSE = "dhPause", PAUSES = "dhPauses", VACCINE = "dhVaccineUntil", LAST = "dhLastRoll", TURNED = "dhTurned";

    private Infection() {}

    /** Ticks until turning, 0 when healthy. */
    public static int left(ServerPlayer p) {
        return p.getPersistentData().getInt(LEFT);
    }

    public static int stage(int left) {
        return left <= 0 ? 0 : left > 12000 ? 1 : left > 4800 ? 2 : 3;
    }

    public static int vaccineLeft(ServerPlayer p) {
        long until = p.getPersistentData().getLong(VACCINE);
        return (int) Math.max(0, until - time(p));
    }

    public static int pauseLeft(ServerPlayer p) {
        return p.getPersistentData().getInt(PAUSE);
    }

    private static long time(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    public static void roll(ServerPlayer p, float multiplier) {
        CompoundTag t = p.getPersistentData();
        if (p.isCreative() || t.getInt(LEFT) > 0) return;
        long now = time(p);
        long cd = Config.INFECTION_COOLDOWN.get() * 20L;
        if (t.contains(LAST) && now - t.getLong(LAST) < cd && now >= t.getLong(LAST)) return;
        t.putLong(LAST, now);
        double chance = vaccineLeft(p) > 0 ? 0.01 : Config.INFECTION_CHANCE.get() * multiplier * GearItems.infectionShare(p) * (1 - Math.min(0.6, Ench.worn(p, Ench.SKIN) * 0.05));
        if (p.getRandom().nextDouble() < chance) infect(p);
    }

    public static void infect(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        t.putInt(LEFT, TOTAL);
        t.putInt(PAUSE, 0);
        t.putInt(PAUSES, 0);
        p.displayClientMessage(Component.translatable("msg.deadhorizon.infected"), false);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ZOMBIE_INFECT, SoundSource.PLAYERS, 1F, 0.8F);
    }

    /** Called every 20 ticks. */
    public static void tick(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        int left = t.getInt(LEFT);
        if (left <= 0 || !p.isAlive()) return;
        if (t.getInt(PAUSE) > 0) {
            t.putInt(PAUSE, t.getInt(PAUSE) - 20);
            return;
        }
        left -= 20;
        t.putInt(LEFT, Math.max(left, 1));
        if (left <= 0) {
            t.putBoolean(TURNED, true);
            t.putInt(LEFT, 0);
            p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
            return;
        }
        int stage = stage(left);
        if (left % 800 == 0) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 1F, 0.7F);
            WaveManager.addNoise(p.serverLevel(), p.blockPosition(), 15);
        }
        if (stage >= 2) {
            p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, 0, true, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, false));
        }
        if (stage == 3) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, true, false, false));
        }
    }

    /** True once if this death was caused by turning. */
    public static boolean consumeTurned(ServerPlayer p) {
        boolean b = p.getPersistentData().getBoolean(TURNED);
        p.getPersistentData().remove(TURNED);
        return b;
    }

    public static boolean pause(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        if (t.getInt(LEFT) <= 0 || t.getInt(PAUSES) >= 2) return false;
        t.putInt(PAUSES, t.getInt(PAUSES) + 1);
        t.putInt(PAUSE, 18000);
        return true;
    }

    public static boolean cure(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        int left = t.getInt(LEFT);
        if (left <= 0) return false;
        t.putInt(LEFT, 0);
        t.putInt(PAUSE, 0);
        if (stage(left) == 3) p.setHealth(Math.min(p.getHealth(), 5F));
        return true;
    }

    public static void vaccinate(ServerPlayer p) {
        p.getPersistentData().putLong(VACCINE, time(p) + 72000L);
    }

}
