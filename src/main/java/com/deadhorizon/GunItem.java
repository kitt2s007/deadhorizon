package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Hitscan gun. The client only asks to fire; every shot is resolved on the server. */
public class GunItem extends Item {
    private static final String AMMO = "Ammo";
    private static final Map<UUID, Double> NEXT_SHOT = new HashMap<>();
    private static final Map<UUID, Reload> RELOADS = new HashMap<>();

    private record Reload(int slot, long endTick) {}

    public final GunType gun;

    public GunItem(GunType gun) {
        super(new Item.Properties().stacksTo(1));
        this.gun = gun;
    }

    public static int ammo(ItemStack s) {
        return s.hasTag() ? s.getTag().getInt(AMMO) : 0;
    }

    public static void setAmmo(ItemStack s, int n) {
        s.getOrCreateTag().putInt(AMMO, n);
    }

    public static void clearState() {
        NEXT_SHOT.clear();
        RELOADS.clear();
    }

    // ---------------------------------------------------------------- firing

    public static void fire(ServerPlayer p, boolean aiming) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem item) || p.isSpectator() || !p.isAlive() || Downed.is(p) || Story.locked || RELOADS.containsKey(p.getUUID())) return;
        GunType g = item.gun;
        double now = p.server.getTickCount();
        double next = Math.max(NEXT_SHOT.getOrDefault(p.getUUID(), 0.0), now);
        if (next > now + Ench.ticksPerShot(stack) * 2 + 40) next = now; // stale value from another world
        int shots = 0;
        while (next < now + 1 && shots < 3) {
            if (ammo(stack) <= 0) {
                if (shots == 0) startReload(p);
                break;
            }
            shoot(p, g, aiming);
            if (!p.getAbilities().instabuild && p.getRandom().nextInt(10) >= Ench.on(stack, Ench.THRIFT)) setAmmo(stack, Math.max(0, ammo(stack) - g.cost()));
            next += Ench.ticksPerShot(stack);
            shots++;
        }
        NEXT_SHOT.put(p.getUUID(), next);
    }

    private static void shoot(ServerPlayer p, GunType g, boolean aiming) {
        ServerLevel level = p.serverLevel();
        Vec3 from = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        ItemStack held = p.getMainHandItem();
        Arms.Perk perk = Arms.perk(held);
        float power = Arms.power(held);
        if (g == GunType.SALAMANDER || g == GunType.SOUL) {
            SentryBlockEntity.flames(level, from.add(0, -0.25, 0), look, g.range, g.damage * power, p, g == GunType.SOUL);
            if (level.getGameTime() % 10 < 2) level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("fire.loop"), SoundSource.PLAYERS, 0.8F, 1F);
            loud(p, g);
            return;
        }
        if (g == GunType.GL6) {
            Thrown.toss(p, Thrown.Kind.SHELL, new ItemStack(DeadHorizon.GRENADE.get()), 2.4F);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.launcher"), SoundSource.PLAYERS, 1F, 1F);
            loud(p, g);
            return;
        }
        if (g == GunType.CRYO) {
            Special.freeze(level, from.add(0, -0.25, 0), look, g.range, g.damage * power, p);
            if (level.getGameTime() % 8 < 2) level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.cryo"), SoundSource.PLAYERS, 0.7F, 1F);
            loud(p, g);
            return;
        }
        if (g == GunType.ABYSS) {
            Thrown.toss(p, Thrown.Kind.HOLE, new ItemStack(DeadHorizon.ABYSS_SHARD.get()), 1.7F, g.damage * power);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.heavy"), SoundSource.PLAYERS, 1.2F, 0.6F);
            loud(p, g);
            return;
        }
        if (g == GunType.SWARM || g == GunType.DOOM) {
            boolean doom = g == GunType.DOOM;
            for (int i = 0; i < (doom ? 1 : 2); i++) Thrown.toss(p, doom ? Thrown.Kind.DOOM : Thrown.Kind.BEE, new ItemStack(doom ? DeadHorizon.CRYSTAL.get() : Items.GLOWSTONE_DUST), doom ? 2.2F : 1.1F + i * 0.25F, g.damage * power);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get(doom ? "gun.doom" : "gun.swarm"), SoundSource.PLAYERS, doom ? 1.6F : 0.7F, 0.95F + level.random.nextFloat() * 0.1F);
            loud(p, g);
            return;
        }
        if (g == GunType.ACID || g == GunType.DISC) {
            Thrown.toss(p, g == GunType.ACID ? Thrown.Kind.ACID : Thrown.Kind.DISC, new ItemStack(g == GunType.ACID ? Items.SLIME_BALL : DeadHorizon.SAW_BLADE.get()), g == GunType.ACID ? 1.8F : 2.0F, g.damage * power);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get(g == GunType.ACID ? "gun.acid" : "gun.disc"), SoundSource.PLAYERS, 1F, 0.95F + level.random.nextFloat() * 0.1F);
            loud(p, g);
            return;
        }
        if (g == GunType.LASER) power *= Special.heat(p);
        if (g == GunType.BLOODMG) power *= 1 + (Special.heat(p) - 1) * 0.5F; // the longer, the worse
        boolean reaped = g == GunType.REAPER && p.getPersistentData().getBoolean("dhReap");
        if (reaped) {
            power *= 2;
            p.getPersistentData().putBoolean("dhReap", false);
        }
        int pierce = g.pierce + Ench.on(held, Ench.PIERCE);
        float headBonus = Sets.wears(p, GearItems.Armor.HUNTER) ? 1.35F : 1F;
        float spread = g.spread * (aiming ? 0.35F : 1F);
        if (g == GunType.FLARE) {
            Thrown.toss(p, Thrown.Kind.FLARE, new ItemStack(DeadHorizon.FLARE.get()), 1.9F);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.launcher"), SoundSource.PLAYERS, 1.5F, 1.4F);
            loud(p, g);
            return;
        }
        Skin skin = Skin.of(p.getMainHandItem());
        Map<LivingEntity, Float> damage = new HashMap<>();
        List<Vec3> ends = new ArrayList<>();
        Map<LivingEntity, Boolean> heads = new HashMap<>();
        for (int i = 0; i < g.pellets; i++) {
            float pitch = p.getXRot() + (float) level.random.nextGaussian() * spread * 0.5F;
            float yaw = p.getYRot() + (float) level.random.nextGaussian() * spread * 0.5F;
            if (g == GunType.TRIDENT) yaw = p.getYRot() + (i - 1) * (aiming ? 1.2F : 3.2F);
            Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
            Vec3 to = from.add(dir.scale(g.range));
            HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
            List<Hit> hits = new ArrayList<>();
            for (Entity e : level.getEntities(p, new AABB(from, to).inflate(1.0))) {
                if (!(e instanceof LivingEntity le) || !le.isAlive() || e instanceof Player || e instanceof Survivor || e instanceof StoryNpc n && !n.foe()) continue; // never into friends
                Optional<Vec3> at = e.getBoundingBox().inflate(0.12).clip(from, to);
                at.ifPresent(v -> hits.add(new Hit(le, v, from.distanceToSqr(v))));
            }
            hits.sort(Comparator.comparingDouble(Hit::dist));
            Vec3 end = to;
            for (int h = 0; h < hits.size() && h <= pierce; h++) {
                Hit hit = hits.get(h);
                boolean head = hit.at.y > hit.target.getY() + hit.target.getBbHeight() * 0.76;
                damage.merge(hit.target, g.damage * power * (head ? g.headMultiplier * headBonus : 1F) * Special.shatter(level, hit.target, g), Float::sum);
                heads.merge(hit.target, head, Boolean::logicalOr);
                if (i < 4) level.sendParticles(DeadHorizon.BLOOD.get(), hit.at.x, hit.at.y, hit.at.z, head ? 9 : 5, 0.06, 0.06, 0.06, 0.14);
                if (hit.target instanceof HordeZombie z) z.hitHeight = (float) ((hit.at.y - z.getY()) / z.getBbHeight());
                if (h == pierce) end = hit.at;
            }
            if (hits.isEmpty() && block instanceof net.minecraft.world.phys.BlockHitResult b && block.getType() != HitResult.Type.MISS) {
                var n = b.getDirection().getNormal();
                Vec3 q = to.add(n.getX() * 0.012, n.getY() * 0.012, n.getZ() * 0.012);
                level.sendParticles(DeadHorizon.BULLET_HOLE.get(), q.x, q.y, q.z, 0, n.getX(), n.getY(), n.getZ(), 1);
                if (i < 2) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(b.getBlockPos())), q.x, q.y, q.z, 2, 0.02, 0.02, 0.02, 0.04);
            }
            Vec3 muzzle = from.add(dir.scale(1.2)).add(0, -0.15, 0);
            ends.add(end);
            if (i == 0 && !aiming && level.random.nextInt(3) == 0) { // a wisp beside the line of fire, never in front of the sights
                Vec3 side = Vec3.directionFromRotation(0, p.getYRot() + 90).scale(0.45);
                level.sendParticles(ParticleTypes.SMOKE, muzzle.x + side.x, muzzle.y - 0.15, muzzle.z + side.z, 1, 0, 0, 0, 0.005);
            }
        }
        if (g == GunType.ARC && !damage.isEmpty()) {
            LivingEntity first = damage.keySet().iterator().next();
            SentryBlockEntity.chain(level, first.getBoundingBox().getCenter(), first, 4, g.damage * power * 0.6F, p);
        }
        if (g == GunType.THUNDER && !damage.isEmpty()) {
            LivingEntity first = damage.keySet().iterator().next();
            SentryBlockEntity.chain(level, first.getBoundingBox().getCenter(), first, 6, g.damage * power * 0.7F, p);
        }
        if (g == GunType.MAGNET) Special.pull(level, ends.get(0), 8, p);
        Vec3 hitAt = damage.isEmpty() ? null : damage.keySet().iterator().next().getBoundingBox().getCenter();
        float one = g.damage * power * Math.min(4, g.pellets);
        if (g != GunType.BOLT && g != GunType.ARC && g != GunType.LASER && g != GunType.NAIL && g != GunType.MBOW && g != GunType.TRIDENT && g != GunType.MAGNET && g != GunType.THUNDER) {
            Vec3 side = Vec3.directionFromRotation(0, p.getYRot() + 90);
            Vec3 at = from.add(look.scale(0.55)).add(side.scale(0.28)).add(0, -0.24, 0);
            level.sendParticles(DeadHorizon.SHELL.get(), at.x, at.y, at.z, 0, side.x * 0.12, 0.14, side.z * 0.12, 1);
        }
        damage.forEach((target, amount) -> {
            if (target instanceof HordeZombie z) z.headshot = heads.get(target);
            target.invulnerableTime = 0;
            float dealt = Arms.before(perk, level.random, amount);
            target.hurt(level.damageSources().playerAttack(p), dealt);
            target.invulnerableTime = 0;
            boolean killed = !target.isAlive();
            Net.sendHit(p, heads.get(target), killed);
            Arms.after(p, held, perk, target, dealt / Math.max(1, g.pellets / 3F), killed);
            if (g == GunType.NAIL || g == GunType.TRIDENT) Special.pin(level, target);
            if (g == GunType.DRAGON) target.setSecondsOnFire(5);
            if (killed && g == GunType.REAPER) p.getPersistentData().putBoolean("dhReap", true);
            if (killed) p.heal(0.6F * Ench.on(held, Ench.LEECH));
            if (g.pellets > 1) target.knockback(g == GunType.SAWED ? 2.2 : 0.9, p.getX() - target.getX(), p.getZ() - target.getZ());
        });
        if (hitAt != null) { // the two enchantments that touch the ones standing near
            int blast = Ench.on(held, Ench.BURST), arc = Ench.on(held, Ench.ARC);
            if (blast > 0 && level.random.nextInt(100) < 6 + blast * 6) Blast.at(level, hitAt, 2.4, Math.min(120, 6 + one * 0.7F), p, false);
            if (arc > 0 && level.random.nextInt(100) < 6 + arc * 7) SentryBlockEntity.chain(level, from.add(look), damage.keySet().iterator().next(), 2 + arc, Math.min(90, 5 + one * 0.5F), p);
        }
        int tint = skin != null ? skin.color : perk != null ? perk.color : g == GunType.ARC ? 0x6FD8FF : g == GunType.VOID ? 0xC070FF : g == GunType.LASER ? 0xFF3A48 : g == GunType.BLOODMG ? 0xFF4058 : g == GunType.THUNDER ? 0x9FE8FF : g == GunType.MAGNET ? 0xB48CFF : g == GunType.DRAGON ? 0xFF8A2A : g == GunType.REAPER ? (reaped ? 0xFF2038 : 0xC8F0D8) : 0xFFE2A8;
        if (g != GunType.BOLT || skin != null) Net.beam(level, p.getId(), from, ends, tint, g == GunType.VOID ? 0.14F : g == GunType.LASER ? 0.03F + 0.03F * (power / Arms.power(held)) : g.damage >= 30 ? 0.06F : skin != null ? 0.045F : 0.026F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get(voice(g)), SoundSource.PLAYERS, 1F, 0.95F + level.random.nextFloat() * 0.1F);
        if (skin != null) level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("skin." + skin.id), SoundSource.PLAYERS, 0.7F, 1F);
        loud(p, g);
    }

    static String voice(GunType g) {
        return switch (g) {
            case P9 -> "gun.pistol";
            case BOLT -> "gun.crossbow";
            case PUMP, BREAKER, SAWED, DRAGON -> "gun.shotgun";
            case MBOW -> "gun.crossbow";
            case TRIDENT -> "gun.nail";
            case STORM -> "gun.smg";
            case BLOODMG -> "gun.battle";
            case REAPER -> "gun.heavy";
            case THUNDER -> "gun.thunder";
            case MAGNET -> "gun.magnet";
            case NAIL -> "gun.nail";
            case TWIN -> "gun.smg";
            case LASER -> "gun.laser";
            case R44 -> "gun.magnum";
            case V9 -> "gun.smg";
            case K45 -> "gun.suppressed";
            case A5 -> "gun.rifle";
            case W14, N7, MG7 -> "gun.battle";
            case LR7 -> "gun.sniper";
            case B50 -> "gun.heavy";
            case VULCAN -> "gun.minigun";
            case VOID -> "gun.heavy";
            default -> "tesla.zap";
        };
    }

    private static void loud(ServerPlayer p, GunType g) {
        double quiet = Sets.wears(p, GearItems.Armor.HUNTER) ? 0.5 : 1;
        WaveManager.addNoise(p.serverLevel(), p.blockPosition(), g.noise * quiet * g.ticksPerShot() / 20.0);
        HordeZombie.wakeAround(p.serverLevel(), p.position(), 2 + g.noise * quiet * 1.3);
    }

    private record Hit(LivingEntity target, Vec3 at, double dist) {}

    // ---------------------------------------------------------------- reloading

    public static void startReload(ServerPlayer p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem item) || RELOADS.containsKey(p.getUUID())) return;
        if (ammo(stack) > Ench.magazine(stack) - Math.max(1, item.gun.perItem() / 2)) return;
        if (!p.getAbilities().instabuild && count(p, item.gun.ammo.get()) == 0) {
            if (p.tickCount % 8 == 0) p.level().playSound(null, p.blockPosition(), ModSounds.get("gun.empty"), SoundSource.PLAYERS, 0.6F, 1F);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.no_ammo", item.gun.ammo.get().getDescription()), true);
            return;
        }
        int ticks = Ench.reloadTicks(stack);
        RELOADS.put(p.getUUID(), new Reload(p.getInventory().selected, p.server.getTickCount() + ticks));
        p.getCooldowns().addCooldown(item, ticks);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.reload_out"), SoundSource.PLAYERS, 0.8F, 1F);
    }

    /** Called once per tick for each player. */
    public static void tickReload(ServerPlayer p) {
        Reload r = RELOADS.get(p.getUUID());
        if (r == null) return;
        ItemStack stack = p.getMainHandItem();
        if (p.getInventory().selected != r.slot || !(stack.getItem() instanceof GunItem item) || !p.isAlive()) {
            RELOADS.remove(p.getUUID());
            return;
        }
        if (p.server.getTickCount() < r.endTick) return;
        RELOADS.remove(p.getUUID());
        int need = Ench.magazine(stack) - ammo(stack);
        int per = item.gun.perItem();
        int got = p.getAbilities().instabuild ? need : take(p, item.gun.ammo.get(), Math.max(1, need / per)) * per;
        setAmmo(stack, Math.min(Ench.magazine(stack), ammo(stack) + got));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.get("gun.reload_in"), SoundSource.PLAYERS, 0.8F, 1F);
    }

    /** Oak planks, white wool and cobblestone stand for any planks, wool or basic stone. */
    static boolean matches(ItemStack s, Item what) {
        if (what == Items.OAK_PLANKS) return s.is(ItemTags.PLANKS);
        if (what == Items.WHITE_WOOL) return s.is(ItemTags.WOOL);
        if (what == Items.COBBLESTONE) return s.is(ItemTags.STONE_CRAFTING_MATERIALS);
        return s.is(what);
    }

    public static int count(Player p, Item what) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (matches(s, what)) n += s.getCount();
            else if (s.getItem() instanceof BackpackItem) n += Supply.count(s, what);
        }
        return n;
    }

    public static int take(Player p, Item what, int max) {
        int got = 0;
        for (int i = 0; i < p.getInventory().getContainerSize() && got < max; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!matches(s, what)) continue;
            int n = Math.min(max - got, s.getCount());
            s.shrink(n);
            got += n;
        }
        for (int i = 0; i < p.getInventory().getContainerSize() && got < max; i++) got += Supply.take(p, p.getInventory().getItem(i), what, max - got);
        return got;
    }

    // ---------------------------------------------------------------- item behaviour

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new com.deadhorizon.client.GunFx());
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        return true;
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        return true;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem() || Skin.of(oldStack) != Skin.of(newStack);
    }

    /** The purple shimmer would paint the whole gun; the star in the name tells it instead. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /** The ordinary table and the anvil take guns too. */
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return !stack.isEnchanted();
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 15;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Arms.name(stack, super.getName(stack));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.min(13, Math.round(13F * ammo(stack) / Ench.magazine(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xF2B632;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        Arms.describe(stack, lines);
        lines.add(Component.translatable("tip.deadhorizon.gun1", gun.pellets > 1 ? gun.pellets + "x" + Math.round(gun.damage * Arms.power(stack)) : "" + Math.round(gun.damage * Arms.power(stack)),
                gun.rpm, Math.round(gun.damage * Arms.power(stack) * gun.pellets * gun.rpm / 60F)).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tip.deadhorizon.gun2", ammo(stack), Ench.magazine(stack), gun.ammo.get().getDescription()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tip.deadhorizon.gun3", gun.range, gun.noise).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tip.deadhorizon.gun4").withStyle(ChatFormatting.DARK_AQUA));
        Skin skin = Skin.of(stack);
        if (skin != null) lines.add(Component.translatable("tip.deadhorizon.skin", Component.translatable("item.deadhorizon.skin_" + skin.id)).withStyle(s -> s.withColor(skin.color)));
    }
}
