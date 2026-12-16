package gg.moonflower.etched.client.sound;

import net.minecraft.client.sounds.AudioStream;

public interface SoundStreamModifier {

    AudioStream modifyStream(AudioStream stream);
}
