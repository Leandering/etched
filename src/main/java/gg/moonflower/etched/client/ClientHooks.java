package gg.moonflower.etched.client;

import gg.moonflower.etched.client.screen.EditMusicLabelScreen;
import gg.moonflower.etched.client.sound.SoundTracker;
import gg.moonflower.etched.common.ClientBridge;
import gg.moonflower.etched.common.blockentity.AlbumJukeboxBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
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
 * Client implementation of {@link ClientBridge.Hooks}.
 */
public final class ClientHooks implements ClientBridge.Hooks {

    @Override
    public void playAlbum(AlbumJukeboxBlockEntity blockEntity, BlockState state, Level level, BlockPos pos, boolean restart) {
        SoundTracker.playAlbum(blockEntity, state, level, pos, restart);
    }

    @Override
    public void playRadio(@Nullable String url, BlockState state, CommonLevelAccessor level, BlockPos pos) {
        SoundTracker.playRadio(url, state, level, pos);
    }

    @Override
    public void stopBlockSound(BlockPos pos) {
        SoundTracker.stopBlockSound(pos);
    }

    @Override
    public boolean isBlockSoundPlaying(BlockPos pos) {
        SoundInstance sound = SoundTracker.getBlockSound(pos);
        return sound != null && Minecraft.getInstance().getSoundManager().isActive(sound);
    }

    @Override
    public boolean isEntitySoundPlaying(Entity entity) {
        SoundInstance sound = SoundTracker.getEntitySound(entity.getId());
        return sound != null && Minecraft.getInstance().getSoundManager().isActive(sound);
    }

    @Override
    public void openMusicLabelScreen(Player player, InteractionHand hand, ItemStack stack) {
        Minecraft.getInstance().setScreen(new EditMusicLabelScreen(player, hand, stack));
    }
}
