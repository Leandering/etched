package gg.moonflower.etched.common.network;

import gg.moonflower.etched.common.network.play.*;
import gg.moonflower.etched.common.network.play.handler.EtchedServerPlayPacketHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Registers all Etched payloads.
 *
 * <p>Call {@link #init()} from the common mod initializer. Client-side receivers live in
 * {@code gg.moonflower.etched.client.ClientMessages}.</p>
 */
public class EtchedMessages {

    private static boolean initialized;

    /**
     * Registers payload types and server-side handlers. Must run during mod initialization.
     */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        // Client
        PayloadTypeRegistry.clientboundPlay().register(ClientboundInvalidEtchUrlPacket.TYPE, ClientboundInvalidEtchUrlPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClientboundPlayBlockMusicPacket.TYPE, ClientboundPlayBlockMusicPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClientboundPlayEntityMusicPacket.TYPE, ClientboundPlayEntityMusicPacket.CODEC);

        // Server
        PayloadTypeRegistry.serverboundPlay().register(ServerboundEditMusicLabelPacket.TYPE, ServerboundEditMusicLabelPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ServerboundEditMusicDiscPacket.TYPE, ServerboundEditMusicDiscPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ServerboundApplyDiscDyesPacket.TYPE, ServerboundApplyDiscDyesPacket.CODEC);

        // Bidirectional
        PayloadTypeRegistry.clientboundPlay().register(SetAlbumJukeboxTrackPacket.TYPE, SetAlbumJukeboxTrackPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetAlbumJukeboxTrackPacket.TYPE, SetAlbumJukeboxTrackPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SetUrlPacket.TYPE, SetUrlPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetUrlPacket.TYPE, SetUrlPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ServerboundEditMusicLabelPacket.TYPE, (payload, context) ->
                context.server().execute(() -> EtchedServerPlayPacketHandler.handleEditMusicLabel(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(ServerboundEditMusicDiscPacket.TYPE, (payload, context) ->
                context.server().execute(() -> EtchedServerPlayPacketHandler.handleEditMusicDisc(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(ServerboundApplyDiscDyesPacket.TYPE, (payload, context) ->
                context.server().execute(() -> EtchedServerPlayPacketHandler.handleApplyDiscDyes(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SetAlbumJukeboxTrackPacket.TYPE, (payload, context) ->
                context.server().execute(() -> EtchedServerPlayPacketHandler.handleSetAlbumJukeboxTrack(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SetUrlPacket.TYPE, (payload, context) ->
                context.server().execute(() -> EtchedServerPlayPacketHandler.handleSetUrl(payload, context.player())));
    }

}
