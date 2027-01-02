package com.deadhorizon;

import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DeadHorizon.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEvents {
    private ModEvents() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent e) {
        for (ZombieType z : ZombieType.values()) e.put(DeadHorizon.ZOMBIES.get(z).get(), HordeZombie.attributes(z).build());
        e.put(DeadHorizon.GUARD.get(), Guard.attributes().build());
        e.put(DeadHorizon.SCRAP_BOT.get(), ScrapBot.attributes().build());
        e.put(DeadHorizon.BICYCLE_ENTITY.get(), Bicycle.attributes().build());
        e.put(DeadHorizon.STORY_NPC.get(), StoryNpc.attributes().build());
        e.put(DeadHorizon.SURVIVOR.get(), Survivor.attributes().build());
        e.put(DeadHorizon.MOTORBIKE_ENTITY.get(), Motorbike.attributes().build());
    }

    @SubscribeEvent
    public static void placements(SpawnPlacementRegisterEvent e) {
        for (ZombieType z : ZombieType.values()) {
            e.register(DeadHorizon.ZOMBIES.get(z).get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
