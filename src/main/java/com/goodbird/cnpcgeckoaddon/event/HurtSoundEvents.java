package com.goodbird.cnpcgeckoaddon.event;

import com.goodbird.cnpcgeckoaddon.entity.EntityCustomModel;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import noppes.npcs.entity.EntityCustomNpc;

/**
 * Hurt sound is independent of animation state.
 * Fires once per successful damage application on a gecko NPC.
 * Fabric 版本：使用 ServerLivingEntityEvents.AFTER_DAMAGE（仅在服务端触发）。
 */
public class HurtSoundEvents {

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!(entity instanceof EntityCustomNpc npc)) return;
            if (damageTaken <= 0) return;
            onLivingHurt(npc, damageTaken);
        });
    }

    public static void onLivingHurt(EntityCustomNpc npc, float amount) {
        Entity model = npc.modelData.getEntity(npc);
        if (!(model instanceof EntityCustomModel em)) return;

        String sound = pickWeightedHurtSound(em, npc);
        if (sound == null || sound.isEmpty()) return;

        ResourceLocation loc;
        try {
            loc = ResourceLocation.parse(sound);
        } catch (Exception e) {
            return;
        }
        npc.level().playSound(null, npc.blockPosition(),
                SoundEvent.createVariableRangeEvent(loc),
                SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static String pickWeightedHurtSound(EntityCustomModel em, EntityCustomNpc npc) {
        int totalWeight = 0;
        int validCount = 0;
        for (int i = 0; i < em.hurtAnimCount; i++) {
            String snd = em.hurtSoundNames[i];
            if (snd != null && !snd.isEmpty()) {
                totalWeight += Math.max(em.hurtWeights[i], 0);
                validCount++;
            }
        }
        if (validCount == 0) return null;
        if (totalWeight <= 0) {
            int idx = npc.getRandom().nextInt(validCount);
            int n = 0;
            for (int i = 0; i < em.hurtAnimCount; i++) {
                String snd = em.hurtSoundNames[i];
                if (snd != null && !snd.isEmpty()) {
                    if (n++ == idx) return snd;
                }
            }
            return null;
        }
        int rand = npc.getRandom().nextInt(totalWeight);
        int cumulative = 0;
        for (int i = 0; i < em.hurtAnimCount; i++) {
            String snd = em.hurtSoundNames[i];
            if (snd != null && !snd.isEmpty()) {
                cumulative += Math.max(em.hurtWeights[i], 0);
                if (rand < cumulative) return snd;
            }
        }
        return null;
    }
}
