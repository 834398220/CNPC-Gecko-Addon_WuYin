package com.goodbird.cnpcgeckoaddon.client.model;

import com.goodbird.cnpcgeckoaddon.entity.EntityCustomModel;
import com.goodbird.cnpcgeckoaddon.mixin.impl.GeoModelAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class ModelCustom extends GeoModel<EntityCustomModel> {

    @Override
    public ResourceLocation getAnimationResource(EntityCustomModel animatable) {
        if(!GeckoLibCache.getBakedAnimations().containsKey(animatable.animResLoc)){
            return ResourceLocation.fromNamespaceAndPath("cnpcgeckoaddon","animations/none.animations.json");
        }
        return animatable.animResLoc;
    }

    @Override
    public ResourceLocation getModelResource(EntityCustomModel animatable) {
        if(!GeckoLibCache.getBakedModels().containsKey(animatable.modelResLoc)){
            return ResourceLocation.fromNamespaceAndPath("cnpcgeckoaddon","geo/modelnotfound.geo.json");
        }
        if(!GeckoLibCache.getBakedAnimations().containsKey(animatable.animResLoc)){
            return ResourceLocation.fromNamespaceAndPath("cnpcgeckoaddon","geo/animfilenotfound.geo.json");
        }
        return animatable.modelResLoc;
    }

    @Override
    public ResourceLocation getTextureResource(EntityCustomModel animatable) {
        if(!GeckoLibCache.getBakedModels().containsKey(animatable.modelResLoc)){
            return ResourceLocation.fromNamespaceAndPath("cnpcgeckoaddon","textures/model/alphabet.png");
        }
        if(!GeckoLibCache.getBakedAnimations().containsKey(animatable.animResLoc)){
            return ResourceLocation.fromNamespaceAndPath("cnpcgeckoaddon","textures/model/alphabet.png");
        }
        return animatable.textureResLoc;
    }

    /** 每个实体实例自己的动画时间轴（animTime, lastGameTickTime），按 instanceId 存。 */
    private final java.util.Map<Long, double[]> instanceTimeCache = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void handleAnimations(EntityCustomModel animatable, long instanceId, AnimationState<EntityCustomModel> animationState, float partialTick) {
        GeoModelAccessor accessor = (GeoModelAccessor) this;
        // 4.8.2 的 GeoModel.handleAnimations 优先读 DataTickets.TICK，读不到才退回
        // 「影子实体自己的 tickCount」。EntityCustomModel 不参与世界 tick，tickCount 恒为 0，
        // 动画时间轴就会停在第一帧。这里显式注入 getTick() 的时间。
        double hostTick = animatable.getTick(animatable);
        animationState.setData(DataTickets.TICK, hostTick);

        // 4.8.2 把 animTime / lastGameTickTime 存在 GeoModel 的单例字段里，
        // 多个 NPC 共用同一个 ModelCustom 实例时时间轴会互相污染：A 和 B 交替渲染时
        // 差值在两者之间来回跳，表现为动画抖动鬼畜或一直停在第一帧。
        // 这里按 instanceId 保存 / 恢复这两个字段，实现每实例独立时间轴。
        double[] saved = this.instanceTimeCache.get(instanceId);
        if (saved != null) {
            accessor.setAnimTime(saved[0]);
            accessor.setLastGameTickTime(saved[1]);
        } else {
            accessor.setAnimTime(0.0);
            accessor.setLastGameTickTime(hostTick);
        }

        super.handleAnimations(animatable, instanceId, animationState, partialTick);

        if (this.instanceTimeCache.size() > 1024) this.instanceTimeCache.clear();
        this.instanceTimeCache.put(instanceId, new double[]{accessor.getAnimTime(), accessor.getLastGameTickTime()});

        animatable.ownAnimTime = animationState.getAnimationTick();
        animatable.ownLastGameTickTime = animatable.getAnimatableInstanceCache().getManagerForId(instanceId).getLastUpdateTime();
        // 注意：不要在这里调 setLastRenderedInstance(-1)。
        // 在 4.8.2 里这字段是「同一帧同一实例只处理一次」的去重判据，清掉会破坏去重。
    }

    @Override
    public void setCustomAnimations(EntityCustomModel animatable, long instanceId, AnimationState<EntityCustomModel> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        GeoBone head = getAnimationProcessor().getBone(animatable.headBoneName);

        if (head != null) {
            EntityModelData entityData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);

            head.setRotX(entityData.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(entityData.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }
}
