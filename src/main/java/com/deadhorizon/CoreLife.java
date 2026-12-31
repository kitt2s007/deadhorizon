package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The core is alive: it wants to be shown something before it grows, and every level it learns to defend itself. */
public final class CoreLife {
    public static final int SHIELD = 0, BOLT = 1, HEAL = 2, FROST = 3, AMMO = 4;

    private CoreLife() {}

    /** One choice for every level above the first, also for cores that were raised before 6.0. */
    public static int picks(WorldData d) {
        return Math.max(0, d.coreLevel - 1 - java.util.Arrays.stream(d.powers).sum());
    }

    /** What has to be done before a level, besides paying for it. The heart is checked and taken when upgrading. */
    static boolean trial(ServerPlayer p, WorldData d, int to) {
        return switch (to) {
            case 2 -> d.trialRounds >= 3;
            case 3 -> d.trialLeader;
            case 4 -> Cost.have(p, DeadHorizon.GENE_CORE.get()) > 0;
            case 5 -> deep(p, d);
            case 6 -> d.bestNight >= KILLS[0];
            case 7 -> d.sewn >= SEWN;
            case 8 -> d.bestNight >= KILLS[1];
            case 9 -> Integer.bitCount(d.lairs & 15) >= 3;
            default -> (d.lairs >> Lairs.HIVE & 1) != 0;
        };
    }

    public static final int SEWN = 15;
    /** Zombies in a single night, for level 6 and 8. */
    public static final int[] KILLS = {120, 250};

    static void slain(ServerLevel level, WorldData d) {
        if (d.tonight <= d.bestNight) return;
        d.bestNight = d.tonight;
        d.setDirty();
        if (d.coreLevel == 5 && d.bestNight == KILLS[0] || d.coreLevel == 7 && d.bestNight == KILLS[1]) done(level, d);
    }

    static void sewnKill(ServerLevel level) {
        WorldData d = WorldData.get(level);
        if (d.sewn >= SEWN) return;
        d.sewn++;
        d.setDirty();
        if (d.sewn == SEWN && d.coreLevel == 6) done(level, d);
    }

    /** Every morning the core has made some ammunition. */
    static void morning(ServerLevel level, WorldData d) {
        int n = d.powers[AMMO];
        if (n == 0) return;
        for (net.minecraft.world.item.ItemStack s : java.util.List.of(new net.minecraft.world.item.ItemStack(DeadHorizon.AMMO_9MM.get(), Math.min(64, 30 * n)), new net.minecraft.world.item.ItemStack(DeadHorizon.AMMO_556.get(), Math.min(64, 30 * n)), new net.minecraft.world.item.ItemStack(DeadHorizon.AMMO_762.get(), Math.min(64, 20 * n)), new net.minecraft.world.item.ItemStack(DeadHorizon.AMMO_12GA.get(), Math.min(64, 10 * n)), new net.minecraft.world.item.ItemStack(DeadHorizon.BATTERY.get(), n))) {
            net.minecraft.world.item.ItemStack left = d.storage.addItem(s);
            if (!left.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, d.core.above(), left);
        }
        WaveManager.say(level, Component.translatable("msg.deadhorizon.core_ammo").withStyle(ChatFormatting.AQUA));
    }

    /** Worlds from before 6.0 did not write down who killed the queen; her core in the bag is proof enough. */
    static boolean deep(ServerPlayer p, WorldData d) {
        if (d.trialDeep) return true;
        for (var t : d.stats.values()) if (t.getInt("deep") > 0) return true;
        return d.legacy && Cost.have(p, DeadHorizon.VOID_CORE.get()) > 0;
    }

    static void survived(ServerLevel level, WorldData d, int rounds) {
        if (rounds <= d.trialRounds) return;
        int need = d.coreLevel == 1 ? 3 : 999;
        boolean news = d.trialRounds < need && rounds >= need;
        d.trialRounds = rounds;
        d.setDirty();
        if (news) done(level, d);
    }

    static void leader(ServerLevel level, WorldData d) {
        if (d.trialLeader || d.round < WaveManager.BOSS_ROUND) return;
        d.trialLeader = true;
        d.setDirty();
        if (d.coreLevel == 2) done(level, d);
    }

    /** Somebody beat one of the five for the first time. */
    static void lair(ServerLevel level, WorldData d) {
        if (d.coreLevel == 8 && Integer.bitCount(d.lairs & 15) == 3 || d.coreLevel == 9 && (d.lairs >> Lairs.HIVE & 1) != 0) done(level, d);
    }

    static void lord(ServerLevel level) {
        WorldData d = WorldData.get(level);
        if (d.trialDeep) return;
        d.trialDeep = true;
        d.setDirty();
        if (d.coreLevel == 4) done(level, d);
    }

    private static void done(ServerLevel level, WorldData d) {
        WaveManager.say(level, Component.translatable("msg.deadhorizon.trial_done", d.coreLevel + 1).withStyle(ChatFormatting.AQUA));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(ModSounds.get("core.level"), SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    static void choose(ServerPlayer p, int n) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        if (n < 0 || n >= d.powers.length || d.core == null || !DeadHorizon.isOverworld(level) || p.blockPosition().distSqr(d.core) > 64 || picks(d) <= 0) return;
        d.powers[n]++;
        d.setDirty();
        Net.burst(level, Vec3.atCenterOf(d.core).add(0, 1, 0), 3, new int[]{0x6FD8FF, 0xFFE15A, 0xFF5A6C, 0xC8F0FF, 0xFFB45A}[n], 3F);
        level.playSound(null, d.core, ModSounds.get("armor.revive"), SoundSource.BLOCKS, 1.4F, 1.1F);
        WaveManager.say(level, Component.translatable("msg.deadhorizon.power_chosen", p.getGameProfile().getName(), Component.translatable("power.deadhorizon." + n), d.powers[n]).withStyle(ChatFormatting.AQUA));
        Net.sendCore(p);
    }

    /** The shield takes a part of every blow. */
    static int soften(WorldData d, int amount) {
        return d.powers[SHIELD] == 0 ? amount : Math.max(1, Math.round(amount * (1 - Math.min(0.6F, 0.15F * d.powers[SHIELD]))));
    }

    static void tick(ServerLevel level, WorldData d) {
        long now = level.getGameTime();
        if (d.core == null || d.critical > 0 || now % 10 != 0) return;
        Vec3 at = Vec3.atCenterOf(d.core).add(0, 0.6, 0);
        int shield = d.powers[SHIELD], bolt = d.powers[BOLT], heal = d.powers[HEAL];
        if (shield > 0 && now % 30 == 0) {
            HordeZombie near = null;
            double best = 7 * 7;
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(7), z -> z.isAlive() && !z.asleep())) {
                double q = z.distanceToSqr(at);
                if (q < best) {
                    best = q;
                    near = z;
                }
                if (q < 16 && !z.kind.heavy()) z.knockback(0.9 + 0.2 * shield, at.x - z.getX(), at.z - z.getZ());
            }
            if (near != null) {
                SentryBlockEntity.chain(level, at, near, 2 + shield, 10F + 8F * shield, null);
                level.playSound(null, d.core, ModSounds.get("armor.spark"), SoundSource.BLOCKS, 0.9F, 0.9F);
            }
        }
        int pause = 260 - 50 * Math.min(4, bolt);
        if (bolt > 0 && now % pause < 10) {
            HordeZombie worst = null;
            double r = CoreBlock.radius(d.coreLevel) + 10;
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(r, 30, r), z -> z.isAlive() && !z.asleep() && level.canSeeSky(z.blockPosition().above())))
                if (worst == null || z.getMaxHealth() + z.getHealth() > worst.getMaxHealth() + worst.getHealth()) worst = z;
            if (worst != null) {
                LightningBolt l = EntityType.LIGHTNING_BOLT.create(level);
                if (l != null) {
                    l.moveTo(worst.position());
                    l.setVisualOnly(true);
                    level.addFreshEntity(l);
                }
                for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, worst.getBoundingBox().inflate(3), HordeZombie::isAlive)) {
                    z.invulnerableTime = 0;
                    z.hurt(level.damageSources().lightningBolt(), (z == worst ? 45F : 22F) * bolt);
                    z.invulnerableTime = 0;
                }
            }
        }
        int frost = d.powers[FROST];
        if (frost > 0 && now % 20 == 0) {
            double r = 10 + 5 * frost;
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(r, 14, r), z -> z.isAlive() && !z.asleep())) {
                z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, Math.min(3, z.kind.heavy() ? frost / 2 : frost - 1), false, false));
                level.sendParticles(ParticleTypes.SNOWFLAKE, z.getX(), z.getY() + 1, z.getZ(), 2, 0.3, 0.6, 0.3, 0.01);
            }
        }
        if (heal > 0 && now % 60 == 0) {
            for (ServerPlayer p : level.players()) if (d.inBase(p) && p.isAlive() && !p.isSpectator() && !Downed.is(p) && p.getHealth() < p.getMaxHealth()) {
                p.heal(0.5F + 0.5F * heal);
                level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.7, p.getZ(), 1, 0.3, 0.2, 0.3, 0);
            }
            double r = CoreBlock.radius(d.coreLevel);
            for (Survivor s : level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(r, 16, r), s -> s.isAlive() && s.getHealth() < s.getMaxHealth())) s.heal(heal * 2F);
            for (ScrapBot b : level.getEntitiesOfClass(ScrapBot.class, new AABB(d.core).inflate(r, 16, r), b -> !b.broken())) b.heal(heal * 2F);
        }
    }
}
