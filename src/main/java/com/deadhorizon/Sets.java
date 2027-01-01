package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Armour against teeth: how much of a bite each piece stops, and what a full set can do. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID)
public final class Sets {
    private static final UUID HEAVY = UUID.fromString("5b1f3a52-7a1e-4a6e-9a25-2f1cfe1a5001");
    private static final int REVIVE = 20 * 60 * 10;
    private static boolean busy;

    private Sets() {}

    public static boolean wears(LivingEntity p, GearItems.Armor a) {
        for (ItemStack s : p.getArmorSlots()) if (!(s.getItem() instanceof ArmorItem i) || i.getMaterial() != a) return false;
        return true;
    }

    /** Share of a zombie's damage a full set of this material takes away, before ordinary armour counts. */
    public static float bite(ArmorMaterial m) {
        if (m instanceof GearItems.Armor a) return a.bite;
        if (m == ArmorMaterials.NETHERITE) return 0.56F;
        if (m == ArmorMaterials.DIAMOND) return 0.42F;
        if (m == ArmorMaterials.IRON) return 0.20F;
        if (m == ArmorMaterials.CHAIN || m == ArmorMaterials.TURTLE) return 0.15F;
        if (m == ArmorMaterials.GOLD) return 0.12F;
        return 0.06F;
    }

    public static float guard(LivingEntity p) {
        float f = 0;
        float more = 0;
        for (ItemStack s : p.getArmorSlots()) if (s.getItem() instanceof ArmorItem i) {
            f += bite(i.getMaterial()) / 4;
            more += STEP * Math.min(Arms.MAX_LEVEL, Arms.level(s)) / 4;
        }
        return Math.min(0.90F, 1 - (1 - Math.min(0.84F, f)) * (1 - more));
    }

    /** Each level of a full set takes this share of what still got through. */
    public static final float STEP = 0.035F;
    private static final UUID HEARTS = UUID.fromString("5b1f3a52-7a1e-4a6e-9a25-2f1cfe1a5002");

    /** Health this one piece adds. */
    public static float life(ItemStack s) {
        if (!(s.getItem() instanceof ArmorItem i)) return 0;
        float f = i.getMaterial() instanceof GearItems.Armor a ? a.life() / 4F : i.getMaterial() == ArmorMaterials.NETHERITE ? 1F : 0F;
        return f + Math.min(Arms.MAX_LEVEL, Arms.level(s)) * 0.2F;
    }

    /** One blow of the dead never takes more than a part of the health, less with better armour. So no boss kills with a single hit, and good armour survives five. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void cap(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof Enemy)) return;
        float g = guard(p);
        if (g < 0.1F) return;
        e.setAmount(Math.min(e.getAmount(), p.getMaxHealth() * (0.68F - 0.58F * g)));
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof LivingEntity by) || !(by instanceof Enemy)) return;
        e.setAmount(e.getAmount() * (1 - guard(p)));
        // magic and roars go through plates, but thick ones still help
        if (e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) e.setAmount(e.getAmount() * (1 - Math.min(0.45F, p.getArmorValue() * 0.016F)));
        int grit = Ench.worn(p, Ench.GRIT);
        if (grit > 0 && p.getHealth() < p.getMaxHealth() * 0.4F) e.setAmount(e.getAmount() * (1 - Math.min(0.4F, grit * 0.04F)));
        int repel = Ench.worn(p, Ench.REPEL);
        if (repel > 0 && e.getSource().getDirectEntity() == by && p.getRandom().nextInt(100) < Math.min(60, repel * 8) && !(by instanceof HordeZombie z && z.kind.giant())) {
            by.setDeltaMovement(by.position().subtract(p.position()).normalize().scale(by instanceof HordeZombie z && z.kind.heavy() ? 0.7 : 1.5).add(0, 0.45, 0));
            by.hurtMarked = true;
            p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        if (e.getSource().getDirectEntity() == by && wears(p, GearItems.Armor.FROST)) {
            by.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, by instanceof HordeZombie z && z.kind.heavy() ? 2 : 9, false, false));
            by.setTicksFrozen(260);
            Net.burst(p.serverLevel(), by.getBoundingBox().getCenter(), 4, 0xBFEBFF, 0.9F);
        }
        if (busy || e.getSource().getDirectEntity() != by) return;
        busy = true;
        try {
            ServerLevel s = p.serverLevel();
            if (wears(p, GearItems.Armor.SPIKED)) {
                by.invulnerableTime = 0;
                by.hurt(s.damageSources().thorns(p), 9F);
                s.sendParticles(DeadHorizon.BLOOD.get(), by.getX(), by.getY() + 1, by.getZ(), 8, 0.2, 0.3, 0.2, 0.1);
            } else if (wears(p, GearItems.Armor.EMBER)) by.setSecondsOnFire(6);
            else if (wears(p, GearItems.Armor.SHOCK) && s.getGameTime() - p.getPersistentData().getLong("dhShock") > 20) {
                p.getPersistentData().putLong("dhShock", s.getGameTime());
                SentryBlockEntity.chain(s, p.position().add(0, 1, 0), by, 7, 16F, p);
                s.playSound(null, p.blockPosition(), ModSounds.get("armor.spark"), SoundSource.PLAYERS, 1F, 1F);
            }
        } finally {
            busy = false;
        }
    }

    /** Every wound you deal feeds the blood armour. */
    @SubscribeEvent
    public static void feed(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() instanceof Enemy && p.isAlive() && wears(p, GearItems.Armor.BLOOD)) p.heal(Math.min(1.2F, 0.1F + e.getAmount() * 0.02F));
    }

    /** Hunters of the night are seen late. */
    @SubscribeEvent
    public static void seen(net.minecraftforge.event.entity.living.LivingEvent.LivingVisibilityEvent e) {
        if (e.getEntity() instanceof Player p && wears(p, GearItems.Armor.NIGHT)) e.modifyVisibility(0.45);
    }

    /** A titan does not fall, he lands. */
    @SubscribeEvent
    public static void land(net.minecraftforge.event.entity.living.LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !wears(p, GearItems.Armor.TITAN) && !wears(p, GearItems.Armor.DOOM)) return;
        e.setDamageMultiplier(e.getDamageMultiplier() * 0.25F);
        if (e.getDistance() < 3 || !wears(p, GearItems.Armor.TITAN)) return;
        ServerLevel s = p.serverLevel();
        Net.burst(s, p.position().add(0, 0.2, 0), 3, 0xC8B89A, 4F);
        s.playSound(null, p.blockPosition(), ModSounds.get("explosion"), SoundSource.PLAYERS, 0.8F, 1.5F);
        for (LivingEntity x : s.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6, 2, 6), x -> x instanceof Enemy)) {
            x.hurt(s.damageSources().playerAttack(p), Math.min(60F, 10F + e.getDistance() * 4F));
            x.setDeltaMovement(x.position().subtract(p.position()).normalize().scale(0.7).add(0, 0.6, 0));
            x.hurtMarked = true;
        }
    }

    /** The second jump happens on the client; the server only forgets the fall so far. */
    static void leap(ServerPlayer p) {
        if (!wears(p, GearItems.Armor.DOOM)) return;
        p.fallDistance = 0;
        p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY(), p.getZ(), 14, 0.3, 0.05, 0.3, 0.05);
    }

    /** Pockets that fill themselves. */
    @SubscribeEvent
    public static void loot(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof HordeZombie z) || !(e.getSource().getEntity() instanceof ServerPlayer p) || !(p.getMainHandItem().getItem() instanceof GunItem g)) return;
        int n = Ench.worn(p, Ench.SCAVENGE);
        if (n > 0 && p.getRandom().nextInt(100) < Math.min(40, n * 4)) z.spawnAtLocation(new ItemStack(g.gun.ammo.get(), g.gun.perItem() > 1 || g.gun.tier == 4 ? 1 : 4 + p.getRandom().nextInt(5)));
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(DamageTypeTags.IS_FIRE) && wears(p, GearItems.Armor.EMBER)) e.setCanceled(true);
    }

    /** Runs before a player is knocked down. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGH)
    public static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !wears(p, GearItems.Armor.VOID) && Ench.on(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), Ench.SECOND) == 0) return;
        long now = p.server.overworld().getGameTime(), until = p.getPersistentData().getLong("dhRevive");
        if (now < until) return;
        p.getPersistentData().putLong("dhRevive", now + REVIVE);
        e.setCanceled(true);
        p.setHealth(p.getMaxHealth() * 0.6F);
        p.removeAllEffects();
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 3));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
        ServerLevel s = p.serverLevel();
        Net.burst(s, p.position().add(0, 1, 0), 1, 0xD49CFF, 3F);
        s.playSound(null, p.blockPosition(), ModSounds.get("armor.revive"), SoundSource.PLAYERS, 1.5F, 1F);
        for (LivingEntity x : s.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), x -> x instanceof Enemy)) {
            x.knockback(2.5, p.getX() - x.getX(), p.getZ() - x.getZ());
            x.hurtMarked = true;
        }
        p.sendSystemMessage(Component.translatable("msg.deadhorizon.void_saved", REVIVE / 1200).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    static void tick(Player p) {
        if (p.tickCount % 10 != 0) return;
        if (!p.level().isClientSide) {
            if (wears(p, GearItems.Armor.NIGHT) || wears(p, GearItems.Armor.DOOM)) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            int rush = Ench.on(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET), Ench.RUSH);
            if (rush > 0 && !p.level().getEntitiesOfClass(HordeZombie.class, p.getBoundingBox().inflate(9), z -> z.isAlive() && !z.asleep()).isEmpty()) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, rush - 1, true, false, false));
        }
        if (wears(p, GearItems.Armor.EMBER)) {
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, false));
            p.clearFire();
            if (p.level() instanceof ServerLevel s && p.isInLava()) s.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 6, 0.4, 0.6, 0.4, 0.02);
        }
        var health = p.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && !p.level().isClientSide) {
            double want = 0;
            for (ItemStack s : p.getArmorSlots()) want += life(s);
            want = Math.round(want);
            AttributeModifier now = health.getModifier(HEARTS);
            if ((now == null ? 0 : now.getAmount()) != want) {
                float share = p.getHealth() / p.getMaxHealth();
                health.removeModifier(HEARTS);
                if (want > 0) health.addTransientModifier(new AttributeModifier(HEARTS, "dh armour", want, AttributeModifier.Operation.ADDITION));
                if (now != null && now.getAmount() > want) p.setHealth(Math.max(1F, Math.min(p.getMaxHealth(), p.getHealth())));
                else if (share > 0.999F) p.setHealth(p.getMaxHealth());
            }
        }
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        boolean on = wears(p, GearItems.Armor.IRONCLAD), has = speed.getModifier(HEAVY) != null;
        if (on && !has) speed.addTransientModifier(new AttributeModifier(HEAVY, "dh heavy armour", -0.08, AttributeModifier.Operation.MULTIPLY_TOTAL));
        else if (!on && has) speed.removeModifier(HEAVY);
    }
}
