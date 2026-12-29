package com.deadhorizon.client;

import com.deadhorizon.Options;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class Particles {
    private Particles() {}

    static class Bit extends TextureSheetParticle {
        private final float spin;

        Bit(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet set, float size, int life, float gravity, float spin) {
            super(level, x, y, z);
            xd = vx;
            yd = vy;
            zd = vz;
            quadSize = size;
            lifetime = life;
            this.gravity = gravity;
            this.spin = spin;
            roll = oRoll = random.nextFloat() * Mth.TWO_PI;
            pickSprite(set);
        }

        @Override
        public void tick() {
            oRoll = roll;
            if (!onGround) roll += spin;
            super.tick();
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
        }
    }

    /** A mark that lies flat on the side of the block that was hit. */
    static class Hole extends TextureSheetParticle {
        private final Vector3f[] corners = new Vector3f[4];

        Hole(ClientLevel level, double x, double y, double z, double nx, double ny, double nz, SpriteSet set) {
            super(level, x, y, z);
            lifetime = 160 + random.nextInt(60);
            hasPhysics = false;
            pickSprite(set);
            Vec3 n = new Vec3(nx, ny, nz).normalize();
            Vec3 a = Math.abs(n.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), b = n.cross(a);
            double s = 0.075, t = random.nextInt(4) * Math.PI / 2;
            for (int i = 0; i < 4; i++) {
                double r = t + Math.PI / 4 + i * Math.PI / 2;
                corners[i] = a.scale(Math.cos(r) * s * 1.41).add(b.scale(Math.sin(r) * s * 1.41)).toVector3f();
            }
        }

        @Override
        public void tick() {
            if (age++ >= lifetime) remove();
            if (age > lifetime - 20) alpha = (lifetime - age) / 20F;
        }

        @Override
        public void render(VertexConsumer out, Camera cam, float partial) {
            Vec3 c = cam.getPosition();
            float px = (float) (x - c.x), py = (float) (y - c.y), pz = (float) (z - c.z);
            int light = getLightColor(partial);
            float[] u = {getU1(), getU1(), getU0(), getU0()}, v = {getV1(), getV0(), getV0(), getV1()};
            for (int pass = 0; pass < 2; pass++) // both windings, so it shows from outside on every face
                for (int k = 0; k < 4; k++) {
                    int i = pass == 0 ? k : 3 - k;
                    out.vertex(px + corners[i].x, py + corners[i].y, pz + corners[i].z).uv(u[i], v[i]).color(1F, 1F, 1F, alpha).uv2(light).endVertex();
                }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    record Blood(SpriteSet set) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
            if (!Options.BLOOD.get()) return null;
            return new Bit(l, x, y, z, vx, vy + 0.05, vz, set, 0.035F + l.random.nextFloat() * 0.045F, 24 + l.random.nextInt(24), 0.9F, 0);
        }
    }

    record Shell(SpriteSet set) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
            if (!Options.SHELLS.get()) return null;
            double j = 0.02;
            return new Bit(l, x, y, z, vx + l.random.nextGaussian() * j, vy + l.random.nextGaussian() * j, vz + l.random.nextGaussian() * j, set, 0.045F, 70, 1F, 0.6F);
        }
    }

    record Holes(SpriteSet set) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
            return Options.SHELLS.get() ? new Hole(l, x, y, z, vx, vy, vz, set) : null;
        }
    }
}
