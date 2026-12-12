package com.goodbird.cnpcgeckoaddon.mixin.impl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import software.bernie.geckolib.model.GeoModel;

@Mixin(value = GeoModel.class, remap = false)
public interface GeoModelAccessor {

    @Accessor
    void setLastRenderedInstance(long value);

    /**
     * 4.8.2 的动画时间轴（animTime / lastGameTickTime）是 GeoModel 的单例字段，
     * 多个 NPC 共用同一个 GeoModel 实例时会互相污染。暴露出来做每实例隔离。
     */
    @Accessor("animTime")
    double getAnimTime();

    @Accessor("animTime")
    void setAnimTime(double value);

    @Accessor("lastGameTickTime")
    double getLastGameTickTime();

    @Accessor("lastGameTickTime")
    void setLastGameTickTime(double value);
}
