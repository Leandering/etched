package gg.moonflower.etched.common.network.play;

import gg.moonflower.etched.core.Etched;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

/**
 * Sets the URL of an etching table or radio.
 *
 * <p>The client resolves the link itself (including YouTube via the configured resolver) and sends the
 * track metadata along, so the server never has to reach the internet. {@code validated} tells the server
 * that the client already checked the link and that no further network validation is required.</p>
 *
 * @param url       The URL to set
 * @param artist    The artist resolved by the client, or an empty string
 * @param title     The title resolved by the client, or an empty string
 * @param validated Whether the client already validated (and resolved) this URL
 * @author Jackson, Ocelot
 */
public record SetUrlPacket(String url, String artist, String title, boolean validated) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SetUrlPacket> TYPE = new CustomPacketPayload.Type<>(Etched.etchedPath("set_url"));
    public static final StreamCodec<FriendlyByteBuf, SetUrlPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SetUrlPacket::url,
            ByteBufCodecs.STRING_UTF8, SetUrlPacket::artist,
            ByteBufCodecs.STRING_UTF8, SetUrlPacket::title,
            ByteBufCodecs.BOOL, SetUrlPacket::validated,
            SetUrlPacket::new);

    public SetUrlPacket(@Nullable String url) {
        this(url, "", "", false);
    }

    public SetUrlPacket(@Nullable String url, @Nullable String artist, @Nullable String title, boolean validated) {
        this.url = url != null ? url : "";
        this.artist = artist != null ? artist : "";
        this.title = title != null ? title : "";
        this.validated = validated;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
