package com.goodbird.cnpcgeckoaddon.network;

import com.goodbird.cnpcgeckoaddon.entity.EntityCustomModel;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import noppes.npcs.entity.EntityCustomNpc;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PacketSyncAnimation implements CustomPacketPayload {
    /**
     * 动画未播放成功的缓存：包到达时客户端实体可能还没加载（实体未注册/模型实体未创建），
     * 先存到这里，等实体 tick 时补放。key=实体id，value=待放动画。
     */
    public static final Map<Integer, PendingAnim> PENDING = new ConcurrentHashMap<>();

    public static class PendingAnim {
        public final String animName;
        public final boolean instant;
        public final int priority;
        public int tries = 0;

        public PendingAnim(String animName, boolean instant, int priority) {
            this.animName = animName;
            this.instant = instant;
            this.priority = priority;
        }
    }

    private int id;
    private String animName;
    private boolean instant = false;
    /** 动画优先级，见 EntityCustomModel.PRIO_*。脚本 API 走默认最高优先级。 */
    private int priority = EntityCustomModel.PRIO_SCRIPT;

    public PacketSyncAnimation(int entityId, String animName, boolean instant) {
        this(entityId, animName, instant, EntityCustomModel.PRIO_SCRIPT);
    }

    public PacketSyncAnimation(int entityId, String animName, boolean instant, int priority) {
        this.id = entityId;
        this.animName = animName;
        this.instant = instant;
        this.priority = priority;
    }

    /** 兼容脚本 API 传入的 RawAnimation：只同步其第一段动画名。 */
    public PacketSyncAnimation(int entityId, RawAnimation builder) {
        this(entityId, firstNameOf(builder), false, EntityCustomModel.PRIO_SCRIPT);
    }

    public PacketSyncAnimation() {

    }

    private static String firstNameOf(RawAnimation builder) {
        if (builder == null) return "";
        for (RawAnimation.Stage stage : builder.getAnimationStages()) {
            if (stage != null && stage.animationName() != null) return stage.animationName();
        }
        return "";
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(id);
        buf.writeBoolean(instant);
        buf.writeBoolean(animName != null);
        if (animName != null) {
            buf.writeUtf(animName);
        }
        // 写入/读取顺序一致即可。
        buf.writeVarInt(priority);
    }

    public static PacketSyncAnimation decode(FriendlyByteBuf buf) {
        int id = buf.readInt();
        boolean instant = buf.readBoolean();
        boolean hasAnim = buf.readBoolean();
        String animName = hasAnim ? buf.readUtf() : null;
        // 兼容读取：万一遇到未带优先级的旧包，按最高优先级处理。
        int priority = buf.isReadable() ? buf.readVarInt() : EntityCustomModel.PRIO_SCRIPT;
        return new PacketSyncAnimation(id, animName, instant, priority);
    }

    public static void handle(PacketSyncAnimation packet) {
        // 加入/离开世界时玩家或世界可能为空，保留缓存补播行为。
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            PENDING.put(packet.id, new PendingAnim(packet.animName, packet.instant, packet.priority));
            return;
        }
        Entity entity = level.getEntity(packet.id);
        if (!(entity instanceof EntityCustomNpc npc)) {
            PENDING.put(packet.id, new PendingAnim(packet.animName, packet.instant, packet.priority));
            return;
        }
        if (npc.modelData == null) return;
        if (!(npc.modelData.getEntity(npc) instanceof EntityCustomModel entityCustomModel)) {
            PENDING.put(packet.id, new PendingAnim(packet.animName, packet.instant, packet.priority));
            return;
        }
        PENDING.remove(packet.id);
        entityCustomModel.owner = npc;
        // 按优先级仲裁：低优先级动画（如攻击）不会打断正在播放的脚本/死亡动画
        entityCustomModel.requestManualAnim(packet.animName, packet.instant, packet.priority);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return CustomPacketPayload.createType("cnpcgeckoaddon"+getClass().getSimpleName().toLowerCase());
    }
}
