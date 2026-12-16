package gg.moonflower.etched.common;

import gg.moonflower.etched.common.blockentity.AlbumJukeboxBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.CommonLevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Bridge between common code and client-only behaviour (sound playback, screens).
 *
 * <p>Dedicated servers must never load client classes, so common code calls these no-op methods
 * instead. The client initializer installs a real implementation via {@link #setHooks(Hooks)}.</p>
 */
public final class ClientBridge {

    public interface Hooks {
        void playAlbum(AlbumJukeboxBlockEntity blockEntity, BlockState state, Level level, BlockPos pos, boolean restart);

        void playRadio(@Nullable String url, BlockState state, CommonLevelAccessor level, BlockPos pos);

        void stopBlockSound(BlockPos pos);

        boolean isBlockSoundPlaying(BlockPos pos);

        boolean isEntitySoundPlaying(Entity entity);

        void openMusicLabelScreen(Player player, InteractionHand hand, ItemStack stack);
    }

    private static volatile Hooks hooks;

    private ClientBridge() {
    }

    public static void setHooks(Hooks hooks) {
        ClientBridge.hooks = hooks;
    }

    public static void playAlbum(AlbumJukeboxBlockEntity blockEntity, BlockState state, Level level, BlockPos pos, boolean restart) {
        Hooks h = hooks;
        if (h != null) {
            h.playAlbum(blockEntity, state, level, pos, restart);
        }
    }

    public static void playRadio(@Nullable String url, BlockState state, CommonLevelAccessor level, BlockPos pos) {
        Hooks h = hooks;
        if (h != null) {
            h.playRadio(url, state, level, pos);
        }
    }

    public static void stopBlockSound(BlockPos pos) {
        Hooks h = hooks;
        if (h != null) {
            h.stopBlockSound(pos);
        }
    }

    public static boolean isBlockSoundPlaying(BlockPos pos) {
        Hooks h = hooks;
        return h != null && h.isBlockSoundPlaying(pos);
    }

    public static boolean isEntitySoundPlaying(Entity entity) {
        Hooks h = hooks;
        return h != null && h.isEntitySoundPlaying(entity);
    }

    public static void openMusicLabelScreen(Player player, InteractionHand hand, ItemStack stack) {
        Hooks h = hooks;
        if (h != null) {
            h.openMusicLabelScreen(player, hand, stack);
        }
    }
}
