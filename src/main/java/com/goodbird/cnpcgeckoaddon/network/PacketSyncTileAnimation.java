package com.goodbird.cnpcgeckoaddon.network;

import com.goodbird.cnpcgeckoaddon.tile.TileEntityCustomModel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.entity.BlockEntity;
import noppes.npcs.blocks.tiles.TileScripted;

public class PacketSyncTileAnimation implements CustomPacketPayload {
    private BlockPos pos;
    private String animName;

    public PacketSyncTileAnimation(BlockPos pos, String animName) {
        this.pos = pos;
        this.animName = animName;
    }

    public PacketSyncTileAnimation(){

    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeUtf(animName == null ? "" : animName);
    }

    public static PacketSyncTileAnimation decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String animName = buf.readUtf();
        return new PacketSyncTileAnimation(pos, animName);
    }

    public static void handle(PacketSyncTileAnimation packet) {
        BlockEntity entity = Minecraft.getInstance().player.getCommandSenderWorld().getBlockEntity(packet.pos);
        if(!(entity instanceof TileScripted)) return;
        TileScripted tile = (TileScripted) entity;
        if(tile.renderTile==null){
            tile.renderTile = new TileEntityCustomModel(tile);
        }
        TileEntityCustomModel geckoTile = (TileEntityCustomModel) tile.renderTile;
        geckoTile.manualAnimName = packet.animName;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return CustomPacketPayload.createType("cnpcgeckoaddon"+getClass().getSimpleName().toLowerCase());
    }
}
