package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;
import com.badlogic.gdx.utils.Disposable;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The PC speaker, after beep_seq() and the timer interrupt in DISPIO.ASM. It
 * plays a square wave at the PIT frequency 1193182 Hz divided by a 16-bit
 * divisor, here made by a thread of its own.
 * <p>
 * A sound is a list of (divisor, duration in timer ticks) pairs. A new one
 * takes the place of the one before.
 */
final class PcSpeaker implements Disposable {

  // The sounds from SNARF.H.
  static final int[] BEEP_DEAD = {10000, 18};
  static final int[] BEEP_ILL_KEY = {10000, 1, 8000, 1, 6000, 1};
  static final int[] BEEP_LOCK = {15000, 1, 12000, 1, 9000, 1, 7000, 1, 3000, 1, 1000, 1, 300, 1, 100, 1};
  static final int[] BEEP_TAG = {500, 1, 8000, 1, 750, 1, 8000, 1, 1000, 1};
  static final int[] BEEP_CLICK = {1000, 1, 8000, 1};
  static final int[] BEEP_GOODIES = {5000, 1, 10000, 1, 4000, 1, 1000, 1, 500, 1};
  static final int[] BEEP_KILL = {500, 1};
  static final int[] BEEP_TELEPORT = {2000, 4, 200, 1};
  private static final int[] SILENCE = {};

  private static final double PIT_HZ = 1193182;
  private static final int SAMPLE_RATE = 44100;
  private static final int SAMPLES_PER_TICK = Math.round(SAMPLE_RATE * GameClock.TICK_SECONDS);
  private static final int BUFFER_SAMPLES = 256;
  private static final short AMPLITUDE = (short) (Short.MAX_VALUE / 6);

  private final AudioDevice device;
  private final Thread thread;
  private volatile boolean running = true;
  // The sound to start, until the thread takes it.
  private final AtomicReference<int[]> started = new AtomicReference<>();
  private boolean enabled = true;

  PcSpeaker() {
    AudioDevice audioDevice = null;
    try {
      audioDevice = Gdx.audio.newAudioDevice(SAMPLE_RATE, true);
    } catch (RuntimeException e) {
      Gdx.app.error("PcSpeaker", "no audio device, playing without sound", e);
    }
    device = audioDevice;
    thread = new Thread(this::render, "pc-speaker");
    thread.setDaemon(true);
    if (device != null) {
      thread.start();
    }
  }

  /** Starts a sound, unless sound is off. */
  void play(int... sound) {
    if (enabled) {
      started.set(sound);
    }
  }

  void silence() {
    started.set(SILENCE);
  }

  boolean isEnabled() {
    return enabled;
  }

  void toggleEnabled() {
    enabled = !enabled;
    silence();
  }

  private void render() {
    short[] samples = new short[BUFFER_SAMPLES];
    int[] sound = SILENCE;
    // The next pair of the sound, and what is left of the tone before it.
    int next = 0;
    int samplesLeft = 0;
    double phase = 0;
    double step = 0;
    while (running) {
      int[] newSound = started.getAndSet(null);
      if (newSound != null) {
        sound = newSound;
        next = 0;
        samplesLeft = 0;
      }
      for (int i = 0; i < samples.length; i++) {
        if (samplesLeft == 0 && next < sound.length) {
          step = PIT_HZ / sound[next] / SAMPLE_RATE;
          samplesLeft = sound[next + 1] * SAMPLES_PER_TICK;
          next += 2;
        }
        if (samplesLeft > 0) {
          samplesLeft--;
          samples[i] = phase < 0.5 ? AMPLITUDE : (short) -AMPLITUDE;
          phase += step;
          phase -= Math.floor(phase);
        } else {
          samples[i] = 0;
        }
      }
      device.writeSamples(samples, 0, samples.length);
    }
  }

  @Override
  public void dispose() {
    running = false;
    if (device != null) {
      try {
        thread.join(500);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      device.dispose();
    }
  }
}
