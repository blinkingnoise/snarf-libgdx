package org.blinkingnoise.snarf.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import org.blinkingnoise.snarf.Snarf;

/** Launches the desktop (LWJGL3) application. */
public class Lwjgl3Launcher {
    public static void main(String[] args) {
        if (StartupHelper.startNewJvmIfRequired()) return; // This handles macOS support and helps on Windows.
        createApplication();
    }

    private static Lwjgl3Application createApplication() {
        Snarf game = new Snarf(new SystemFileChooser());
        Lwjgl3ApplicationConfiguration configuration = getDefaultConfiguration();
        configuration.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override
            public void filesDropped(String[] files) {
                game.filesDropped(files);
            }
        });
        return new Lwjgl3Application(game, configuration);
    }

    private static Lwjgl3ApplicationConfiguration getDefaultConfiguration() {
        Lwjgl3ApplicationConfiguration configuration = new Lwjgl3ApplicationConfiguration();
        configuration.setTitle("Snarf");
        //// Vsync limits the frames per second to what your hardware can display, and helps eliminate
        //// screen tearing. This setting doesn't always work on Linux, so the line after is a safeguard.
        configuration.useVsync(true);
        //// Limits FPS to the refresh rate of the currently active monitor, plus 1 to try to match fractional
        //// refresh rates. The Vsync setting above should limit the actual FPS to match the monitor.
        configuration.setForegroundFPS(Lwjgl3ApplicationConfiguration.getDisplayMode().refreshRate + 1);
        //// If you remove the above line and set Vsync to false, you can get unlimited FPS, which can be
        //// useful for testing performance, but can also be very stressful to some hardware.
        //// You may also need to configure GPU drivers to fully disable Vsync; this can cause screen tearing.
        //// 1.5 times the 41x23 tiles of 16 pixels (playfield, status line, bottom bar), each pixel
        //// 1.37 times as high as wide like on an EGA screen (see EgaViewport): 984 x 757.
        configuration.setWindowedMode(984, 757);
        //// Fewer audio buffers than the default 9, so the emulated PC speaker (PcSpeaker) lags
        //// less behind the game: 4 x 512 samples are about 46 ms at 44.1 kHz.
        configuration.setAudioConfig(16, 512, 4);
        //// The Snarf of assets/bug.png; the files are in lwjgl3/src/main/resources/ .
        configuration.setWindowIcon("snarf128.png", "snarf64.png", "snarf32.png", "snarf16.png");
        return configuration;
    }
}
