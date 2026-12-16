package gg.moonflower.etched.client;

import gg.moonflower.etched.client.sound.SoundTracker;
import gg.moonflower.etched.common.item.BoomboxItem;
import gg.moonflower.etched.core.registry.EtchedComponents;
import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * Ticks boomboxes held by entities.
 *
 * <p>NeoForge called {@code Item#onLivingEntityUpdateClient} from {@code LivingEntity#tick}; Fabric has
 * no such hook, so the client tick scans the player's inventory and nearby living entities to start,
 * pause and resume boombox playback.</p>
 */
public final class BoomboxTracker {

    private static final double RANGE = 48.0;
    private static final Map<Integer, ItemStack> PLAYING_RECORDS = new Int2ObjectArrayMap<>();

    private BoomboxTracker() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                return;
            }

            update(client.player);
            for (Entity entity : client.level.getEntities(client.player, client.player.getBoundingBox().inflate(RANGE))) {
                if (entity != client.player && entity instanceof LivingEntity living) {
                    update(living);
                }
            }
        });
    }

    private static void update(LivingEntity entity) {
        ItemStack newPlayingRecord = ItemStack.EMPTY;
        boolean paused = false;

        if (entity instanceof Player player && Minecraft.getInstance().getCameraEntity() == entity) {
            ItemStack carried = player.inventoryMenu.getCarried();
            if (BoomboxItem.hasRecord(carried)) {
                newPlayingRecord = BoomboxItem.getRecord(carried);
                paused = carried.has(EtchedComponents.PAUSED.get());
            }
        }

        if (newPlayingRecord.isEmpty()) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = entity.getItemInHand(hand);
                if (BoomboxItem.hasRecord(stack)) {
                    newPlayingRecord = BoomboxItem.getRecord(stack);
                    paused = stack.has(EtchedComponents.PAUSED.get());
                    break;
                }
            }
        }

        if (entity instanceof Player player && newPlayingRecord.isEmpty() && Minecraft.getInstance().getCameraEntity() == entity) {
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (BoomboxItem.hasRecord(stack)) {
                    newPlayingRecord = BoomboxItem.getRecord(stack);
                    paused = stack.has(EtchedComponents.PAUSED.get());
                    break;
                }
            }
        }

        updatePlaying(entity, newPlayingRecord, paused);
    }

    private static void updatePlaying(Entity entity, ItemStack record, boolean paused) {
        int entityId = entity.getId();
        ItemStack current = PLAYING_RECORDS.getOrDefault(entityId, ItemStack.EMPTY);

        if (record.isEmpty()) {
            if (!current.isEmpty()) {
                SoundTracker.setEntityPaused(entityId, false);
                SoundTracker.playBoombox(entityId, ItemStack.EMPTY);
                PLAYING_RECORDS.remove(entityId);
            }
            return;
        }

        if (ItemStack.matches(current, record)) {
            // Same record: pausing/resuming only toggles the stream, the position is kept.
            SoundTracker.setEntityPaused(entityId, paused);
            return;
        }

        SoundTracker.playBoombox(entityId, record);
        PLAYING_RECORDS.put(entityId, record);
        SoundTracker.setEntityPaused(entityId, paused);
    }
}
