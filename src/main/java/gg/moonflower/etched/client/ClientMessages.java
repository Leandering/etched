package gg.moonflower.etched.client;

import gg.moonflower.etched.client.network.EtchedClientPlayPacketHandler;
import gg.moonflower.etched.common.network.play.ClientboundInvalidEtchUrlPacket;
import gg.moonflower.etched.common.network.play.ClientboundPlayBlockMusicPacket;
import gg.moonflower.etched.common.network.play.ClientboundPlayEntityMusicPacket;
import gg.moonflower.etched.common.network.play.SetAlbumJukeboxTrackPacket;
import gg.moonflower.etched.common.network.play.SetUrlPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Registers all client-side packet receivers.
 */
public final class ClientMessages {

    private ClientMessages() {
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(ClientboundInvalidEtchUrlPacket.TYPE, (payload, context) ->
                context.client().execute(() -> EtchedClientPlayPacketHandler.handleSetInvalidEtch(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ClientboundPlayBlockMusicPacket.TYPE, (payload, context) ->
                context.client().execute(() -> EtchedClientPlayPacketHandler.handlePlayBlockMusicPacket(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ClientboundPlayEntityMusicPacket.TYPE, (payload, context) ->
                context.client().execute(() -> EtchedClientPlayPacketHandler.handlePlayEntityMusicPacket(payload)));
        ClientPlayNetworking.registerGlobalReceiver(SetAlbumJukeboxTrackPacket.TYPE, (payload, context) ->
                context.client().execute(() -> EtchedClientPlayPacketHandler.handleSetAlbumJukeboxTrack(payload)));
        ClientPlayNetworking.registerGlobalReceiver(SetUrlPacket.TYPE, (payload, context) ->
                context.client().execute(() -> EtchedClientPlayPacketHandler.handleSetUrl(payload)));
    }
}
