package com.replaymod.render.utils;

import net.lax1dude.eaglercraft.v1_8.internal.IAudioResource;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformAudio;

public class SoundHandler {

    private final String successSoundLocation = "/assets/replaymod/render_success.wav";

    public void playRenderSuccessSound() {
        playSound(successSoundLocation);
    }

    /**
     * Plays a <b>.wav</b> Sound from the assets. This method does <b>not</b> respect Game Settings like Audio Volume.
     * @param loc The Sound File's path
     */
    public void playSound(String loc) {
        try {
            IAudioResource sound = PlatformAudio.loadAudioData(loc, true);
            if (sound != null) {
                PlatformAudio.beginPlaybackStatic(sound, 1, 1, false);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
