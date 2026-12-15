package com.createcrane.net;

import com.createcrane.CreateCrane;
import com.createcrane.DashboardBlockEntity;
import com.createcrane.LinkRemoteItem;
import com.createcrane.client.DriveController;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, name));
    }

    /** Client to server: which keys the driver is holding. */
    public record Input(BlockPos pos, int keys, boolean stop) implements CustomPacketPayload {
        public static final Type<Input> TYPE = id("input");
        public static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Input::pos, ByteBufCodecs.VAR_INT, Input::keys,
                ByteBufCodecs.BOOL, Input::stop, Input::new);

        @Override
        public Type<Input> type() {
            return TYPE;
        }
    }

    /** Server to client: you started or stopped driving. */
    public record DriveState(BlockPos pos, boolean driving) implements CustomPacketPayload {
        public static final Type<DriveState> TYPE = id("drive_state");
        public static final StreamCodec<RegistryFriendlyByteBuf, DriveState> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, DriveState::pos, ByteBufCodecs.BOOL, DriveState::driving, DriveState::new);

        @Override
        public Type<DriveState> type() {
            return TYPE;
        }
    }

    /** Client to server: move the held Link Remote's selection. */
    public record CycleChannel(int step) implements CustomPacketPayload {
        public static final Type<CycleChannel> TYPE = id("cycle_channel");
        public static final StreamCodec<RegistryFriendlyByteBuf, CycleChannel> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CycleChannel::step, CycleChannel::new);

        @Override
        public Type<CycleChannel> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(Input.TYPE, Input.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && player.level().isLoaded(payload.pos())
                    && player.level().getBlockEntity(payload.pos()) instanceof DashboardBlockEntity dashboard)
                dashboard.receiveInput(player, payload.keys(), payload.stop());
        });
        registrar.playToClient(DriveState.TYPE, DriveState.CODEC,
                (payload, context) -> DriveController.handle(payload.pos(), payload.driving()));
        registrar.playToServer(CycleChannel.TYPE, CycleChannel.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player
                    && player.getMainHandItem().getItem() instanceof LinkRemoteItem)
                LinkRemoteItem.cycle(player, player.getMainHandItem(), payload.step() > 0 ? 1 : -1);
        });
    }
}
