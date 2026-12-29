package com.deadhorizon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Two seats, burns fuel, loud, and runs zombies over. */
public class Motorbike extends Bicycle {
    /** Ticks of riding in one can, and what the tank holds. */
    public static final int CAN = 6000, TANK = CAN * 4;
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(Motorbike.class, EntityDataSerializers.INT);
    private Vec3 last;
    private int soundIn;
    /** Client only: lean and wheel spin. */
    public float lean, spin;

    public Motorbike(EntityType<? extends Motorbike> type, Level level) {
        super(type, level);
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Bicycle.attributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.40);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FUEL, 0);
    }

    public int fuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int v) {
        entityData.set(FUEL, Mth.clamp(v, 0, TANK));
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack held = p.getItemInHand(hand);
        if (held.is(DeadHorizon.FUEL.get())) {
            if (level().isClientSide) return InteractionResult.SUCCESS;
            if (fuel() > TANK - CAN / 2) p.displayClientMessage(Component.translatable("msg.deadhorizon.bike_full"), true);
            else {
                setFuel(fuel() + CAN);
                if (!p.getAbilities().instabuild) held.shrink(1);
                p.displayClientMessage(Component.translatable("msg.deadhorizon.bike_fuel", fuel() * 100 / TANK), true);
            }
            return InteractionResult.CONSUME;
        }
        if (p.isSecondaryUseActive() || getPassengers().size() >= 2 || p.isPassenger()) return InteractionResult.PASS;
        if (!level().isClientSide && p.startRiding(this)) {
            if (fuel() <= 0) p.displayClientMessage(Component.translatable("msg.deadhorizon.bike_empty"), true);
            else if (getPassengers().size() == 1) level().playSound(null, blockPosition(), ModSounds.get("vehicle.start"), SoundSource.NEUTRAL, 0.9F, 1F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return e instanceof Player && getPassengers().size() < 2;
    }

    @Override
    protected void positionRider(Entity e, Entity.MoveFunction move) {
        int seat = getPassengers().indexOf(e);
        if (seat < 0) return;
        e.setYBodyRot(getYRot());
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot).scale(seat == 0 ? 0.12 : -0.52);
        move.accept(e, getX() + f.x, getY() + getPassengersRidingOffset() + e.getMyRidingOffset() + (seat == 0 ? 0 : 0.1), getZ() + f.z);
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.72;
    }

    @Override
    protected float getRiddenSpeed(Player p) {
        float s = super.getRiddenSpeed(p);
        return fuel() <= 0 ? s * 0.18F : isInWater() ? s * 0.3F : s;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 now = position();
        double moved = last == null ? 0 : now.subtract(last).horizontalDistance();
        last = now;
        if (moved > 4) moved = 0; // teleported
        if (level().isClientSide) {
            spin += (float) moved * 2.6F;
            lean = Mth.lerp(0.25F, lean, Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) * 2.2F, -24F, 24F));
            return;
        }
        if (!(level() instanceof ServerLevel s) || !(getControllingPassenger() instanceof Player driver) || fuel() <= 0) return;
        boolean going = moved > 0.06;
        if (tickCount % 4 == 0) setFuel(fuel() - (going ? 4 : 1));
        if (--soundIn <= 0) {
            soundIn = 18;
            float power = (float) Math.min(1, moved / 0.75);
            s.playSound(null, getX(), getY(), getZ(), ModSounds.get("vehicle.engine"), SoundSource.NEUTRAL, 0.35F + power * 0.5F, 0.7F + power * 0.75F);
            WaveManager.addNoise(s, blockPosition(), 6 + power * 12);
            HordeZombie.wakeAround(s, now, 10 + power * 18);
        }
        if (moved < 0.22) return;
        for (HordeZombie z : s.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(0.55, 0.1, 0.55), LivingEntity::isAlive)) {
            if (z.kind.heavy() || z.invulnerableTime > 10) continue;
            z.hurt(damageSources().playerAttack(driver), (float) (moved * 75));
            Vec3 f = Vec3.directionFromRotation(0, getYRot());
            z.push(f.x * 0.8, 0.4, f.z * 0.8);
            z.hurtMarked = true;
            s.sendParticles(DeadHorizon.BLOOD.get(), z.getX(), z.getY() + 0.9, z.getZ(), 10, 0.2, 0.3, 0.2, 0.2);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (source.getEntity() instanceof Player p) {
            if (isVehicle()) return false; // a missed swing must not fold the bike under its riders
            if (!p.getAbilities().instabuild) {
                ItemStack s = new ItemStack(DeadHorizon.MOTORBIKE.get());
                if (fuel() > 0) s.getOrCreateTag().putInt("Fuel", fuel());
                spawnAtLocation(s);
            }
            discard();
            return true;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuel", fuel());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFuel(tag.getInt("Fuel"));
    }
}
