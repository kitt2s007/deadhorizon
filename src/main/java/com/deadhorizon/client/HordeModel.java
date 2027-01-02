package com.deadhorizon.client;

import com.deadhorizon.HordeZombie;
import com.deadhorizon.ZombieType;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * One jointed skeleton (hips, chest, neck, head, jaw, elbows, knees) shared by every zombie.
 * Shapes differ through cube sizes in create(); movement differs through setupAnim().
 */
public class HordeModel extends HierarchicalModel<HordeZombie> {
    private final ZombieType kind;
    private final ModelPart root, hips, chest, neck, head, jaw, armR, foreR, armL, foreL, legR, shinR, legL, shinL;

    public HordeModel(ModelPart root, ZombieType kind) {
        this.kind = kind;
        this.root = root;
        this.hips = root.getChild("hips");
        this.chest = hips.getChild("chest");
        this.neck = chest.getChild("neck");
        this.head = neck.getChild("head");
        this.jaw = head.getChild("jaw");
        this.armR = chest.getChild("arm_r");
        this.foreR = armR.getChild("fore_r");
        this.armL = chest.getChild("arm_l");
        this.foreL = armL.getChild("fore_l");
        this.legR = root.getChild("leg_r");
        this.shinR = legR.getChild("shin_r");
        this.legL = root.getChild("leg_l");
        this.shinL = legL.getChild("shin_l");
    }

    public static LayerDefinition create(ZombieType k) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        if (k == ZombieType.MIMIC) return chest(mesh, root);
        boolean big = k == ZombieType.GOLD_KEEPER || k == ZombieType.SMASHER || k == ZombieType.BUTCHER || k == ZombieType.BROODMOTHER || k == ZombieType.MAGMA_BRUTE || k == ZombieType.ASH_KING || k == ZombieType.DEEP_KING || k == ZombieType.STEEL_GENERAL || k == ZombieType.FURNACE || k == ZombieType.SWARM_MOTHER || k.giant();
        boolean thin = k == ZombieType.CURATOR || k == ZombieType.BLOOD_COUNT || k == ZombieType.SCREAMER || k == ZombieType.LEAPER || k == ZombieType.STALKER || k == ZombieType.WARPER || k == ZombieType.CRAWLER || k == ZombieType.WATCHER || k.floats();
        CubeDeformation none = CubeDeformation.NONE;
        CubeDeformation chestFat = k == ZombieType.BOMBER ? new CubeDeformation(3F, 1F, 3.5F)
                : big ? new CubeDeformation(2.5F, 1F, 2F)
                : k == ZombieType.ARMORED ? new CubeDeformation(1F, 0.4F, 1F)
                : thin ? new CubeDeformation(-0.9F, 0F, -0.5F) : none;
        CubeDeformation limb = thin ? new CubeDeformation(-0.8F, 0.3F, -0.8F) : none;
        CubeDeformation rightLimb = big ? new CubeDeformation(2F, 1.2F, 2F) : limb;
        CubeDeformation leftLimb = k.giant() || k == ZombieType.GOLD_KEEPER || k == ZombieType.STEEL_GENERAL || k == ZombieType.FURNACE || k == ZombieType.SWARM_MOTHER || k == ZombieType.ASH_KING || k == ZombieType.DEEP_KING ? rightLimb : k == ZombieType.SMASHER ? new CubeDeformation(-0.6F, 0F, -0.6F) : limb;
        CubeDeformation headSize = k == ZombieType.ARMORED ? new CubeDeformation(0.7F) : k == ZombieType.ASH_KING ? new CubeDeformation(0.3F) : big ? new CubeDeformation(-0.8F) : none;
        float neckLength = k == ZombieType.SCREAMER ? 4F : k.floats() ? 2F : k == ZombieType.WARPER ? 3F : 0F;
        float side = big ? 8F : k == ZombieType.BOMBER ? 8.5F : thin ? 5F : 6F;

        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(24, 16).addBox(-4, -4, -2, 8, 5, 4, big ? new CubeDeformation(1.2F) : none), PartPose.offset(0, 11, 0));
        CubeListBuilder chestCubes = CubeListBuilder.create().texOffs(0, 16).addBox(-4, -8, -2, 8, 8, 4, chestFat);
        if (k == ZombieType.SPITTER) chestCubes.texOffs(0, 44).addBox(-4, -9, 1, 8, 6, 5);
        if (k == ZombieType.SMASHER) chestCubes.texOffs(0, 44).addBox(-11, -12, -3, 8, 6, 6, new CubeDeformation(1.5F));
        if (k == ZombieType.BOMBER) chestCubes.texOffs(0, 44).addBox(-3, -7, -9, 6, 6, 3);
        if (k == ZombieType.BROODMOTHER) chestCubes.texOffs(0, 44).addBox(-4, -9, 3, 8, 6, 6, new CubeDeformation(3F, 2.6F, 2.4F)).texOffs(0, 44).addBox(-3, -2, 3.5F, 6, 5, 5, new CubeDeformation(2F));
        if (k == ZombieType.COLOSSUS) chestCubes.texOffs(0, 44).addBox(-12, -12, -3, 8, 5, 6, new CubeDeformation(1F)).texOffs(0, 44).addBox(4, -12, -3, 8, 5, 6, new CubeDeformation(1F)).texOffs(0, 44).addBox(-3.5F, -8, -5, 7, 6, 2);
        if (k == ZombieType.SPLITTER) chestCubes.texOffs(0, 44).addBox(-0.7F, -9, -2.8F, 1.4F, 9, 5.6F).texOffs(0, 44).addBox(-5, -5, -1.5F, 10, 1.2F, 3);
        if (k == ZombieType.TOXIC) chestCubes.texOffs(0, 44).addBox(-3.5F, -8, 2, 3, 7, 3).texOffs(0, 44).addBox(0.5F, -8, 2, 3, 7, 3);
        if (k == ZombieType.HEALER) chestCubes.texOffs(0, 44).addBox(-3.5F, -8, 2, 7, 6, 4);
        if (k == ZombieType.CHORUS_HUSK) chestCubes.texOffs(0, 44).addBox(-4.5F, -11, 0, 5, 5, 5, new CubeDeformation(0.6F)).texOffs(0, 44).addBox(0, -7, 2, 5, 5, 4, new CubeDeformation(0.8F));
        if (k == ZombieType.FROZEN || k == ZombieType.MAGMA_BRUTE) for (int i = 0; i < 4; i++) chestCubes.texOffs(0, 44).addBox(-4.5F + i * 2.6F, -12 + i % 2 * 1.5F, 0.5F, 1.3F, 5, 1.3F);
        if (k == ZombieType.ASH_KING) for (int s = -1; s < 2; s += 2) chestCubes.texOffs(0, 44).addBox(s * 8 - 3, -13, -3, 6, 5, 6, new CubeDeformation(1F)).texOffs(0, 44).addBox(s * 9 - 0.6F, -20, -0.6F, 1.2F, 7, 1.2F);
        if (k == ZombieType.VOID_QUEEN) for (int s = -1; s < 2; s += 2) for (int i = 0; i < 3; i++) chestCubes.texOffs(0, 44).addBox(s * (5 + i * 4) - 0.6F, -14 - i * 3, 2 + i, 1.2F, 9 + i * 2, 1.2F);
        if (k == ZombieType.DEEP_KING) for (int s = -1; s < 2; s += 2) { // arms of the deep growing out of the back
            chestCubes.texOffs(0, 44).addBox(s * 8 - 3, -12, -3, 6, 4, 6, new CubeDeformation(1.2F));
            for (int i = 0; i < 4; i++) chestCubes.texOffs(0, 44).addBox(s * (4 + i * 4.2F) - 0.8F, -17 - i % 2 * 4 - i, 3 + i, 1.6F, 13 + i % 2 * 4, 1.6F).texOffs(0, 44).addBox(s * (5.5F + i * 4.2F) - 1.8F, -18 - i % 2 * 4 - i, 2 + i, 3.6F, 1.4F, 1.4F);
        }
        if (k == ZombieType.MAD_DOCTOR) {
            chestCubes.texOffs(0, 44).addBox(-4, -9, 2, 3.4F, 9, 3.4F).texOffs(0, 44).addBox(0.6F, -9, 2, 3.4F, 9, 3.4F);
            for (int s = -1; s < 2; s += 2) for (int i = 0; i < 2; i++) chestCubes.texOffs(0, 44).addBox(s * (6 + i * 3) - 0.5F, -15 + i * 3, 3 + i, 1, 10, 1).texOffs(0, 44).addBox(s * (6 + i * 3) - 0.9F, -17 + i * 3, 1.5F + i, 1.8F, 3, 1.8F);
        }
        if (k == ZombieType.CURATOR) for (int s = -1; s < 2; s += 2) { // tall collar, coat tails and hands that hold nothing
            chestCubes.texOffs(0, 44).addBox(s * 4.5F - 2, -12, 0.5F, 4, 6, 3).texOffs(0, 44).addBox(s * 2.6F - 2, -1, 1.5F, 4, 15, 1.2F);
            for (int i = 0; i < 2; i++) chestCubes.texOffs(0, 44).addBox(s * (7 + i * 4) - 0.6F, -16 - i * 4, 3 + i, 1.2F, 13 + i * 3, 1.2F);
        }
        if (k == ZombieType.GOLD_KEEPER) for (int s = -1; s < 2; s += 2) {
            chestCubes.texOffs(0, 44).addBox(s * 8.6F - 3.5F, -14, -3.5F, 7, 6, 7, new CubeDeformation(1.3F)).texOffs(0, 44).addBox(s * 9 - 2.5F, -18, -2, 5, 4, 5).texOffs(0, 44).addBox(s * 11.5F - 1, -21, -1, 2.4F, 6, 2.4F);
            chestCubes.texOffs(0, 44).addBox(s * 2.5F - 2.5F, -7, -5, 5, 6, 2);
        }
        if (k == ZombieType.BLOOD_COUNT) for (int s = -1; s < 2; s += 2) for (int i = 0; i < 5; i++) chestCubes.texOffs(0, 44).addBox(s * (4 + i * 3.1F) - 1.6F, -13 - (i < 3 ? i * 2 : 8 - i * 1.4F), 2.5F + i * 0.5F, 3.2F, 17 - i * 2.2F, 0.8F);
        if (k == ZombieType.STEEL_GENERAL) for (int s = -1; s < 2; s += 2) {
            chestCubes.texOffs(0, 44).addBox(s * 8.5F - 3.5F, -13, -3.5F, 7, 5, 7, new CubeDeformation(1.1F)).texOffs(0, 44).addBox(s * 8.5F - 1.5F, -17.5F, -9, 3, 3, 13);
            chestCubes.texOffs(0, 44).addBox(s * 8.5F - 0.8F, -20, -0.5F, 1.6F, 3, 1.6F);
        }
        if (k == ZombieType.ICE_QUEEN) for (int s = -1; s < 2; s += 2) for (int i = 0; i < 4; i++) chestCubes.texOffs(0, 44).addBox(s * (4 + i * 3) - 0.8F, -13 - i * 2.4F, 1.5F + i * 0.8F, 1.6F, 11 + i, 1.6F).texOffs(0, 44).addBox(s * (4 + i * 3) - 0.4F, -16 - i * 2.4F, 1.9F + i * 0.8F, 0.8F, 4, 0.8F);
        if (k == ZombieType.FURNACE) {
            chestCubes.texOffs(0, 44).addBox(-5, -7.5F, -5.5F, 10, 8, 2);
            for (int s = -1; s < 2; s += 2) chestCubes.texOffs(14, 42).addBox(s * 5 - 2, -21, 3, 4, 15, 4).texOffs(12, 46).addBox(s * 5 - 2.6F, -22, 2.4F, 5.2F, 2, 5.2F).texOffs(12, 46).addBox(s * 9 - 3, -13, -3, 6, 5, 6, new CubeDeformation(0.8F));
        }
        if (k == ZombieType.SWARM_MOTHER) {
            chestCubes.texOffs(0, 44).addBox(-5, -10, 3, 10, 7, 7, new CubeDeformation(2.4F)).texOffs(0, 44).addBox(-3.5F, -2, 4, 7, 6, 6, new CubeDeformation(2F));
            for (int s = -1; s < 2; s += 2) for (int i = 0; i < 3; i++) chestCubes.texOffs(0, 44).addBox(s * (6 + i * 3.6F) - 0.8F, -18 - i % 2 * 3, 2 - i * 1.5F, 1.6F, 15 + i % 2 * 3, 1.6F).texOffs(0, 44).addBox(s * (7.6F + i * 3.6F) - 1.8F, -19 - i % 2 * 3, 1.4F - i * 1.5F, 3.6F, 1.4F, 1.4F);
        }
        if (k == ZombieType.OMEGA) {
            chestCubes.texOffs(0, 44).addBox(-12, -13, -3, 8, 6, 6, new CubeDeformation(1.4F)).texOffs(0, 44).addBox(4, -13, -3, 8, 6, 6, new CubeDeformation(1.4F));
            for (int i = 0; i < 4; i++) chestCubes.texOffs(0, 44).addBox(-0.8F, -11 + i * 3, 3.6F, 1.6F, 1.6F, 5 - i * 0.6F);
            for (int s = -1; s < 2; s += 2) chestCubes.texOffs(0, 44).addBox(s * 8 - 0.8F, -19, -0.8F, 1.6F, 6, 1.6F).texOffs(0, 44).addBox(s * 11 - 0.7F, -17, -0.7F, 1.4F, 4, 1.4F);
        }
        PartDefinition chest = hips.addOrReplaceChild("chest", chestCubes, PartPose.offset(0, -3, 0));
        if (k == ZombieType.SHIELDER) chest.addOrReplaceChild("door", CubeListBuilder.create().texOffs(0, 44).addBox(-6.5F, -6, -1, 13, 14, 1.5F).texOffs(34, 57).addBox(3, 0, -1.8F, 2.6F, 0.8F, 0.8F), PartPose.offset(0.5F, 0, -6.5F));
        CubeListBuilder neckCubes = CubeListBuilder.create();
        if (neckLength > 0) neckCubes.texOffs(44, 48).addBox(-1.5F, -neckLength - 0.5F, -1.5F, 3, 5, 3);
        PartDefinition neck = chest.addOrReplaceChild("neck", neckCubes, PartPose.offset(0, -8, 0));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 7, 8, headSize), PartPose.offset(0, -neckLength, 0));
        if (k == ZombieType.CURATOR) head.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 44).addBox(-6, -8.6F, -6, 12, 1, 12).texOffs(0, 44).addBox(-3.6F, -16, -3.6F, 7.2F, 8, 7.2F), PartPose.ZERO);
        if (k == ZombieType.STEEL_GENERAL) head.addOrReplaceChild("crest", CubeListBuilder.create().texOffs(0, 44).addBox(-0.8F, -12, -4, 1.6F, 4, 9), PartPose.ZERO);
        if (k == ZombieType.DEEP_KING || k == ZombieType.GOLD_KEEPER || k == ZombieType.ICE_QUEEN || k == ZombieType.SWARM_MOTHER) for (int i = 0; i < 5; i++) head.addOrReplaceChild("crown" + i, CubeListBuilder.create().texOffs(0, 44).addBox(-0.6F, -5 - (2 - Math.abs(i - 2)), -0.6F, 1.2F, 5 + (2 - Math.abs(i - 2)), 1.2F), PartPose.offsetAndRotation(-3.2F + i * 1.6F, -7.4F, -2.6F, 0.15F, 0, (i - 2) * 0.2F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(32, 0).addBox(-3, 0, -4, 6, 2, 6), PartPose.offset(0, -1.2F, 0));

        PartDefinition armR = chest.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 32).addBox(-2, -2, -2, 4, 6, 4, rightLimb), PartPose.offset(-side, -6, 0));
        armR.addOrReplaceChild("fore_r", CubeListBuilder.create().texOffs(16, 32).addBox(-2, 0, -2, 4, 7, 4, rightLimb), PartPose.offset(0, 4, 0));
        PartDefinition armL = chest.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 32).mirror().addBox(-2, -2, -2, 4, 6, 4, leftLimb), PartPose.offset(side, -6, 0));
        armL.addOrReplaceChild("fore_l", CubeListBuilder.create().texOffs(16, 32).mirror().addBox(-2, 0, -2, 4, 7, 4, leftLimb), PartPose.offset(0, 4, 0));

        PartDefinition legR = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(32, 32).addBox(-2, 0, -2, 4, 6, 4, big ? new CubeDeformation(0.8F) : limb), PartPose.offset(-2.1F, 12, 0));
        legR.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(48, 32).addBox(-2, 0, -2, 4, 6, 4, limb), PartPose.offset(0, 6, 0));
        PartDefinition legL = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(32, 32).mirror().addBox(-2, 0, -2, 4, 6, 4, big ? new CubeDeformation(0.8F) : limb), PartPose.offset(2.1F, 12, 0));
        legL.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(48, 32).mirror().addBox(-2, 0, -2, 4, 6, 4, limb), PartPose.offset(0, 6, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** A chest on four legs with teeth along the lid. Uses the joint names of the others. */
    private static LayerDefinition chest(MeshDefinition mesh, PartDefinition root) {
        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(0, 19).addBox(-7, -10, -7, 14, 10, 14), PartPose.offset(0, 24, 0));
        CubeListBuilder lid = CubeListBuilder.create().texOffs(0, 0).addBox(-7, -5, -14, 14, 5, 14);
        PartDefinition chest = hips.addOrReplaceChild("chest", lid, PartPose.offset(0, -9, 7));
        PartDefinition neck = chest.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(56, 0).addBox(-1, -2, -15, 2, 4, 1), PartPose.ZERO); // the lock
        CubeListBuilder up = CubeListBuilder.create(), low = CubeListBuilder.create();
        for (int i = 0; i < 6; i++) {
            up.texOffs(48, 48).addBox(-6.2F + i * 2.2F, 0, -13.4F, 1.3F, 2.6F + i % 2, 1.3F);
            low.texOffs(48, 48).addBox(-5.4F + i * 2.1F, -12.2F - i % 2, -6.4F, 1.3F, 2.6F + i % 2, 1.3F);
        }
        for (int s = -1; s < 2; s += 2) for (int i = 0; i < 3; i++) low.texOffs(48, 48).addBox(s * 6 - 0.6F, -12, -3 + i * 3, 1.2F, 2.4F, 1.2F);
        PartDefinition head = neck.addOrReplaceChild("head", up, PartPose.ZERO);
        head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition armR = chest.addOrReplaceChild("arm_r", CubeListBuilder.create(), PartPose.ZERO), armL = chest.addOrReplaceChild("arm_l", CubeListBuilder.create(), PartPose.ZERO);
        armR.addOrReplaceChild("fore_r", CubeListBuilder.create(), PartPose.ZERO);
        armL.addOrReplaceChild("fore_l", CubeListBuilder.create(), PartPose.ZERO);
        hips.addOrReplaceChild("teeth", low, PartPose.ZERO);
        hips.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(0, 44).addBox(-2, -1, -12, 4, 1, 12), PartPose.offset(0, -10, 2));
        for (int s = 0; s < 2; s++) {
            PartDefinition leg = root.addOrReplaceChild(s == 0 ? "leg_r" : "leg_l", CubeListBuilder.create().texOffs(36, 44).addBox(-1.5F, 0, -1.5F, 3, 6, 3), PartPose.offset(s == 0 ? -5 : 5, 18, -4));
            leg.addOrReplaceChild(s == 0 ? "shin_r" : "shin_l", CubeListBuilder.create().texOffs(36, 44).addBox(-1.5F, 0, -1.5F, 3, 6, 3), PartPose.offset(0, 0, 9));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private void box(HordeZombie z, float swing, float limb, float age) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean shut = z.asleep();
        ModelPart teeth = hips.getChild("teeth"), tongue = hips.getChild("tongue");
        teeth.visible = tongue.visible = head.visible = legR.visible = legL.visible = !shut;
        if (shut) return;
        float bite = attackTime > 0 ? Mth.sin(attackTime * Mth.PI * 3) : 0, open = 0.55F + Mth.sin(age * 0.25F) * 0.12F - bite * 0.5F;
        hips.y = 19F - Math.abs(Mth.sin(limb * 0.7F)) * 3F * swing;
        hips.zRot = Mth.sin(limb * 0.7F) * 0.12F * swing;
        chest.xRot = -Math.max(0.02F, open);
        tongue.xRot = 0.15F + Mth.sin(age * 0.2F) * 0.1F;
        tongue.yRot = Mth.sin(age * 0.13F) * 0.25F;
        legR.xRot = Mth.cos(limb * 1.1F) * 0.5F * swing;
        legL.xRot = -legR.xRot;
        if (z.fall > 0) {
            chest.xRot = -1.9F;
            hips.y = 24F;
            legR.visible = legL.visible = false;
        }
    }

    /** Hides the left arm and leg, so that those of another body can be drawn there. */
    void cut(boolean on) {
        for (ModelPart p : new ModelPart[]{armL, foreL, legL, shinL}) p.skipDraw = on;
    }

    /** Draws only the sewn on parts: a left arm, a left leg and a second head. */
    void sewn(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer to, int light, int overlay, float shade) {
        ModelPart[] all = {hips, chest, neck, head, jaw, armR, foreR, legR, shinR};
        for (ModelPart p : all) p.skipDraw = true;
        cut(false);
        root.render(pose, to, light, overlay, shade, shade, shade, 1F);
        cut(true);
        head.skipDraw = jaw.skipDraw = false;
        float x = neck.x, r = neck.zRot, s = head.xScale;
        neck.x += 4.6F;
        neck.y += 0.8F;
        neck.zRot += 0.62F;
        head.xScale = head.yScale = head.zScale = 0.86F;
        root.render(pose, to, light, overlay, shade, shade, shade, 1F);
        neck.x = x;
        neck.y -= 0.8F;
        neck.zRot = r;
        head.xScale = head.yScale = head.zScale = s;
        for (ModelPart p : all) p.skipDraw = false;
    }

    void toHand(com.mojang.blaze3d.vertex.PoseStack pose) {
        for (ModelPart p : new ModelPart[]{root, hips, chest, armR, foreR}) p.translateAndRotate(pose);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(HordeZombie z, float limbSwing, float swing, float age, float headYaw, float headPitch) {
        if (kind == ZombieType.MIMIC) {
            box(z, swing, limbSwing, age);
            return;
        }
        root.getAllParts().forEach(ModelPart::resetPose);
        int seed = z.getId();
        if (kind == ZombieType.WATCHER && z.mode() == 1) age = seed; // stone does not breathe
        float phase = (seed * 37 % 100) / 100F * Mth.TWO_PI;
        float pace = 0.85F + (seed * 13 % 36) / 100F;
        float walk = limbSwing * 0.6662F * pace + phase;
        if (kind.giant()) walk = limbSwing * (kind == ZombieType.OMEGA ? 0.13F : 0.26F);
        swing = Math.min(1F, swing * (kind.giant() ? 2.2F : 1F));

        head.yRot = headYaw * Mth.DEG_TO_RAD * 0.8F;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.8F;
        neck.zRot = ((seed * 7 % 31) - 15) * Mth.DEG_TO_RAD;

        // slow breathing, then a sudden snap: the "broken puppet" rhythm
        float breath = Mth.sin(age * 0.07F + phase);
        chest.xRot = 0.08F + breath * 0.03F;
        jaw.xRot = 0.12F + Math.max(0F, breath) * 0.12F;
        float cycle = (age + seed * 17 % 200) % 110F;
        if (cycle < 5F) {
            float snap = Mth.sin(cycle / 5F * Mth.PI);
            neck.zRot += snap * (seed % 2 == 0 ? 0.7F : -0.7F);
            chest.zRot += snap * 0.18F;
        }

        legR.xRot = Mth.cos(walk) * 1.1F * swing;
        legL.xRot = Mth.cos(walk + Mth.PI) * 1.1F * swing;
        shinR.xRot = Math.max(0F, Mth.sin(walk)) * 1.2F * swing;
        shinL.xRot = Math.max(0F, Mth.sin(walk + Mth.PI)) * 1.2F * swing;

        switch (kind) {
            case WALKER -> {
                armR.xRot = -0.9F + breath * 0.06F + Mth.cos(walk) * 0.2F * swing;
                armL.xRot = -0.35F + breath * 0.08F;
                foreR.xRot = -0.35F;
                foreL.xRot = -0.2F;
                legL.xRot *= 0.45F; // dragging leg
                shinL.xRot *= 0.2F;
                chest.zRot += Mth.sin(walk) * 0.12F * swing;
            }
            case TOXIC, HEALER, FROZEN, CHORUS_HUSK -> {
                armR.xRot = -0.8F + breath * 0.06F + Mth.cos(walk) * 0.25F * swing;
                armL.xRot = -1.0F + breath * 0.08F - Mth.cos(walk) * 0.2F * swing;
                foreR.xRot = -0.4F;
                foreL.xRot = -0.3F;
                chest.zRot += Mth.sin(walk) * 0.1F * swing;
            }
            case SPLITTER -> {
                armR.xRot = -1.2F + breath * 0.1F + Mth.cos(walk) * 0.3F * swing;
                armL.xRot = -1.2F - breath * 0.1F - Mth.cos(walk) * 0.3F * swing;
                armR.zRot = 0.35F;
                armL.zRot = -0.35F;
                chest.zRot += Mth.sin(age * 0.12F + phase) * 0.14F;
            }
            case SHIELDER -> {
                chest.getChild("door").visible = z.mode() == 0;
                if (z.mode() == 0) {
                    armR.xRot = armL.xRot = -0.95F;
                    armR.yRot = -0.35F;
                    armL.yRot = 0.35F;
                    foreR.xRot = foreL.xRot = -0.35F;
                    chest.xRot = 0.05F;
                } else run(2, walk, swing, 0.8F);
            }
            case THIEF -> {
                run(z.armed() ? 2 : 0, walk, swing, z.armed() ? 0.3F : 1.2F);
                if (z.armed()) {
                    armR.xRot = -1.45F + head.xRot;
                    armR.yRot = -0.1F + head.yRot;
                    foreR.xRot = -0.12F;
                    armL.xRot = -1.35F;
                    armL.yRot = 0.55F;
                    armL.zRot = 0;
                }
            }
            case WATCHER -> {
                float reach = seed % 3 * 0.35F;
                armR.xRot = -1.7F + reach;
                armL.xRot = -1.2F - reach;
                foreR.xRot = -0.5F;
                foreL.xRot = -0.9F;
                neck.zRot = 0;
                neck.xRot = 0.1F;
                chest.xRot = 0.2F;
                chest.zRot = 0;
                jaw.xRot = 0.9F;
            }
            case DIGGER -> {
                run(2, walk, swing, 0.6F);
                armR.xRot = -1.7F + Mth.sin(age * 0.5F) * 0.5F * swing;
            }
            case STALKER -> {
                run(0, walk, swing, 1.3F);
                chest.xRot += 0.3F;
                neck.xRot -= 0.3F;
            }
            case CHARRED -> run(seed % 4, walk, swing, 1.1F);
            case VOIDLING -> {
                run(1, walk, swing, 1.1F);
                neck.zRot += Mth.sin(age * 1.1F + phase) * 0.12F;
            }
            case MAGMA_BRUTE -> brute(z, walk, swing, true);
            case ASH_KING, GOLD_KEEPER, CURATOR, DEEP_KING, STEEL_GENERAL, FURNACE, SWARM_MOTHER, MAD_DOCTOR -> giant(z, walk, swing, age);
            case SOUL_WRAITH, BLOOD_COUNT, WARPER, VOID_QUEEN, ICE_QUEEN -> {
                scream(z, breath, walk, swing);
                if (kind != ZombieType.WARPER) {
                    root.y += -2F + Mth.sin(age * 0.08F + phase) * 1.4F;
                    legR.xRot = legL.xRot = 0.2F + breath * 0.05F;
                    shinR.xRot = shinL.xRot = 0.4F;
                }
            }
            case RUNNER, ARMORED -> run(seed % 4, walk, swing, kind == ZombieType.ARMORED ? 0.7F : 1F);
            case SWARMER -> {
                if (z.climbing()) climb(age * 1.1F + phase);
                else run((seed + 1) % 4, walk, swing, 1.05F);
            }
            case BOMBER -> {
                armR.xRot = -1.15F;
                armR.yRot = -0.55F;
                foreR.xRot = -0.9F;
                armL.zRot = -0.5F;
                chest.zRot += Mth.sin(walk) * 0.25F * swing;
                chest.xRot -= 0.12F;
            }
            case SCREAMER -> scream(z, breath, walk, swing);
            case SPITTER -> spit(z, age, walk, swing);
            case LEAPER, CRAWLER -> crawl(z, walk, swing, age);
            case SMASHER -> brute(z, walk, swing, true);
            case BUTCHER, BROODMOTHER -> brute(z, walk, swing, false);
            case SIREN -> {
                scream(z, breath, walk, swing);
                root.y += -2F + Mth.sin(age * 0.08F + phase) * 1.2F; // floats
                legR.xRot = legL.xRot = 0.15F + breath * 0.05F;
                shinR.xRot = shinL.xRot = 0.35F;
            }
            case PATIENT_ZERO -> {
                run(1, walk, swing, 1.1F);
                neck.zRot += Mth.sin(age * 0.9F) * 0.08F;
                if (z.windup() > 0) {
                    root.y += 3F;
                    chest.xRot = 0.9F;
                    legR.xRot = legL.xRot = -0.9F;
                    shinR.xRot = shinL.xRot = 1.5F;
                    armR.xRot = armL.xRot = 0.8F;
                    jaw.xRot = 1.1F;
                }
            }
            case COLOSSUS, OMEGA -> giant(z, walk, swing, age);
        }

        if (z.asleep()) { // slumped, barely breathing, a twitch now and then
            float sway = Mth.sin(age * 0.03F + phase) * 0.04F;
            if (kind != ZombieType.LEAPER && kind != ZombieType.CRAWLER) {
                chest.xRot = 0.55F + sway;
                neck.xRot = 0.55F;
                head.yRot = head.xRot = 0F;
                armR.xRot = armL.xRot = -0.5F + sway;
                armR.zRot = 0.05F;
                armL.zRot = -0.05F;
                foreR.xRot = foreL.xRot = -0.1F;
            } else neck.xRot = -0.6F;
            jaw.xRot = 0.35F;
            return;
        }
        if (attackTime > 0F && kind != ZombieType.LEAPER && kind != ZombieType.CRAWLER && !kind.giant()) {
            // wind up slowly, strike fast
            float hit = attackTime < 0.4F ? attackTime / 0.4F : 1F - (attackTime - 0.4F) / 0.6F;
            float lift = Mth.sin(hit * Mth.HALF_PI);
            armR.xRot = Mth.lerp(lift, armR.xRot, -2.2F);
            armL.xRot = Mth.lerp(lift, armL.xRot, -1.9F);
            chest.xRot += lift * 0.35F;
            jaw.xRot += lift * 0.5F;
        }
        if (z.hurtTime > 0) {
            float jolt = z.hurtTime / 10F;
            chest.xRot -= jolt * 0.35F;
            chest.yRot += jolt * (seed % 2 == 0 ? 0.3F : -0.3F);
            neck.xRot -= jolt * 0.5F;
        }
        if (z.fall > 0) {
            float d = Math.min(1F, z.fall / (kind.giant() ? 30F : 12F));
            legR.xRot = d * 0.9F;
            shinR.xRot = d * 1.4F;
            armR.zRot += d * 0.9F;
            armL.zRot -= d * 0.7F;
            neck.xRot += d * 0.7F;
        }
    }

    private void giant(HordeZombie z, float walk, float swing, float age) {
        chest.xRot += 0.16F;
        chest.zRot = Mth.sin(walk) * 0.10F * swing;
        neck.xRot = -0.25F;
        neck.zRot = 0F;
        armR.xRot = Mth.cos(walk) * 0.5F * swing - 0.1F;
        armL.xRot = Mth.cos(walk + Mth.PI) * 0.5F * swing - 0.1F;
        armR.zRot = 0.16F;
        armL.zRot = -0.16F;
        foreR.xRot = foreL.xRot = -0.35F;
        legR.xRot *= 0.6F;
        legL.xRot *= 0.6F;
        int w = z.windup();
        if (w <= 0) return;
        switch (z.move()) {
            case 0 -> { // lift a foot, bring it down
                float k = Math.min(1F, w / 8F);
                legR.xRot = -1.25F * k;
                shinR.xRot = 1.2F * k;
                chest.xRot -= 0.35F * k;
                armR.xRot = armL.xRot = -0.9F * k;
            }
            case 1 -> { // boulder overhead, then the throw
                float k = Math.min(1F, w / 7F);
                armR.xRot = Mth.lerp(k, -1.1F, -2.9F);
                armL.xRot = Mth.lerp(k, -1.1F, -2.9F);
                foreR.xRot = foreL.xRot = -0.2F;
                chest.xRot = Mth.lerp(k, 0.55F, -0.35F);
            }
            case 2 -> { // calls the swarm
                chest.xRot = 0.6F;
                armR.xRot = armL.xRot = 0.6F;
                neck.xRot = -0.9F;
                jaw.xRot = 1F + Mth.sin(age * 1.3F) * 0.15F;
            }
            default -> { // roar: arms wide, chest open
                float k = Math.min(1F, Math.min(w, 80 - w) / 12F);
                chest.xRot = Mth.lerp(k, chest.xRot, -0.45F);
                armR.xRot = armL.xRot = -0.5F * k;
                armR.zRot = 1.35F * k;
                armL.zRot = -1.35F * k;
                neck.xRot = -0.5F * k + Mth.sin(age * 1.9F) * 0.06F;
                jaw.xRot = 1.2F * k;
            }
        }
    }

    /** Four ways to run, chosen per zombie. */
    private void run(int style, float walk, float swing, float power) {
        chest.xRot += 0.45F * swing * power;
        neck.xRot -= 0.3F * swing;
        jaw.xRot += 0.35F * swing;
        switch (style) {
            case 0 -> { // arms flung back
                armR.xRot = 0.9F * swing;
                armL.xRot = 1.1F * swing;
                armR.zRot = 0.25F;
                armL.zRot = -0.25F;
            }
            case 1 -> { // flailing
                armR.xRot = -1.4F + Mth.sin(walk * 1.3F) * 1.1F * swing;
                armL.xRot = -1.0F + Mth.cos(walk * 1.1F) * 1.2F * swing;
                foreR.xRot = -0.6F;
                foreL.xRot = -0.4F;
            }
            case 2 -> { // head down charge, one dead arm
                chest.xRot += 0.35F * swing;
                neck.xRot -= 0.4F * swing;
                armR.xRot = -1.5F;
                foreR.xRot = -0.3F;
                armL.xRot = Mth.sin(walk) * 0.25F * swing;
                armL.zRot = -0.1F;
            }
            default -> { // fast limp
                chest.zRot += 0.22F + Mth.sin(walk) * 0.15F * swing;
                legL.xRot *= 0.6F;
                armR.xRot = -1.1F + Mth.cos(walk) * 0.5F * swing;
                armL.xRot = -0.6F;
                foreL.xRot = -1.2F;
            }
        }
    }

    private void climb(float t) {
        chest.xRot = -0.15F;
        neck.xRot = -0.8F;
        jaw.xRot = 0.7F;
        armR.xRot = -2.35F + Mth.sin(t) * 0.55F;
        armL.xRot = -2.35F - Mth.sin(t) * 0.55F;
        foreR.xRot = -0.2F - Mth.cos(t) * 0.2F;
        foreL.xRot = -0.2F + Mth.cos(t) * 0.2F;
        legR.xRot = -0.7F - Mth.sin(t) * 0.7F;
        legL.xRot = -0.7F + Mth.sin(t) * 0.7F;
        shinR.xRot = 1.1F;
        shinL.xRot = 1.1F;
    }

    private void scream(HordeZombie z, float breath, float walk, float swing) {
        armR.xRot = -1.3F;
        armL.xRot = -1.2F;
        foreR.xRot = -1.7F;
        foreL.xRot = -1.8F;
        chest.zRot += Mth.sin(walk * 0.7F) * 0.2F * swing;
        jaw.xRot = 0.5F + breath * 0.1F;
        int w = z.windup();
        if (w <= 0) return;
        float k = Math.max(0F, 1F - w / (kind == ZombieType.SIREN ? 50F : kind == ZombieType.SCREAMER ? 80F : 28F)); // 0..1 over the whole wind-up
        chest.xScale = chest.zScale = 1F + k * 0.35F;
        armR.xRot = Mth.lerp(k, -1.3F, -0.6F);
        armL.xRot = Mth.lerp(k, -1.2F, -0.6F);
        armR.zRot = k * 1.3F;
        armL.zRot = -k * 1.3F;
        foreR.xRot = foreL.xRot = Mth.lerp(k, -1.7F, -0.2F);
        neck.xRot = -k * 0.9F + Mth.sin(w * 1.7F) * 0.05F * k;
        jaw.xRot = 0.5F + k * 1.0F;
    }

    private void spit(HordeZombie z, float age, float walk, float swing) {
        chest.xRot += 0.65F;
        chest.zRot += 0.15F + Mth.sin(age * 0.05F) * 0.1F;
        neck.xRot = -0.7F;
        armR.xRot = -0.6F + Mth.cos(walk) * 0.3F * swing;
        armL.xRot = -0.4F;
        jaw.xRot = 0.35F;
        int w = z.windup();
        if (w <= 0) return;
        float k = 1F - w / 20F;
        if (k < 0.75F) { // pull back
            chest.xRot -= k * 0.9F;
            neck.xRot -= k * 0.5F;
        } else { // whip forward
            chest.xRot += 0.35F;
            neck.xRot += 0.5F;
            jaw.xRot = 1.3F;
        }
    }

    private void crawl(HordeZombie z, float walk, float swing, float age) {
        hips.y = 13F;
        hips.xRot = 1.25F;
        chest.xRot = 0.15F + Mth.sin(age * 0.09F) * 0.04F;
        neck.xRot = -1.35F;
        neck.zRot = Mth.sin(age * 0.045F) * 0.35F; // listening
        armR.xRot = -1.35F + Mth.cos(walk) * 0.9F * swing;
        armL.xRot = -1.35F + Mth.cos(walk + Mth.PI) * 0.9F * swing;
        armR.zRot = 0.35F;
        armL.zRot = -0.35F;
        foreR.xRot = -0.1F;
        foreL.xRot = -0.1F;
        legR.z = legL.z = 2F;
        legR.y = legL.y = 14F;
        legR.xRot = -0.7F + Mth.cos(walk + Mth.PI) * 0.7F * swing;
        legL.xRot = -0.7F + Mth.cos(walk) * 0.7F * swing;
        shinR.xRot = 1.1F;
        shinL.xRot = 1.1F;
        jaw.xRot = 0.3F;
        if (!z.onGround() && z.mode() == 0) { // stretched out in the air
            armR.xRot = armL.xRot = -2.6F;
            legR.xRot = legL.xRot = 0.9F;
            shinR.xRot = shinL.xRot = 0.2F;
            jaw.xRot = 1.1F;
        }
        if (attackTime > 0F) {
            neck.zRot += Mth.sin(attackTime * 18F) * 0.5F;
            jaw.xRot = 1F;
        }
    }

    private void brute(HordeZombie z, float walk, float swing, boolean lopsided) {
        chest.xRot += 0.3F;
        neck.xRot = -0.3F;
        chest.zRot += (lopsided ? 0.12F : 0F) + Mth.sin(walk) * 0.12F * swing;
        armR.xRot = Mth.cos(walk) * 0.45F * swing - 0.15F;
        armL.xRot = Mth.cos(walk + Mth.PI) * 0.4F * swing;
        armR.zRot = 0.15F;
        legR.xRot *= 0.6F;
        legL.xRot *= 0.6F;
        int w = z.windup();
        if (w <= 0) return;
        float k = 1F - w / 20F;
        if (lopsided) { // kneel and paw the ground
            root.y += k * 3F;
            legR.xRot = -1.1F * k;
            shinR.xRot = 1.6F * k;
            chest.xRot += 0.6F * k;
            armL.xRot = -0.8F + Mth.sin(w * 0.9F) * 0.6F;
        } else { // swing the hook overhead
            armR.xRot = -2.6F;
            armR.yRot = Mth.sin(w * 0.8F) * 0.8F;
            chest.yRot = Mth.sin(w * 0.8F) * 0.35F;
        }
    }
}
