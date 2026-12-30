package org.blinkingnoise.snarf.web;

import com.badlogic.gdx.audio.AudioDevice;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioBufferSourceNode;
import org.teavm.jso.webaudio.AudioContext;

/**
 * Plays samples as they come, which the web backend of libGDX can't. Each lot
 * is a sound of its own for the browser, to start right when the one before
 * is over. Only for a thread of its own: like on the desktop, writing waits
 * while there is enough to play.
 */
final class WebAudioDevice implements AudioDevice {

  // Waits from the first to the second, so it doesn't have to wake for each lot.
  private static final double MAX_SECONDS_AHEAD = 0.05;
  private static final double MIN_SECONDS_AHEAD = 0.03;

  private final AudioContext context;
  private final int sampleRate;
  private final int channels;
  private float volume = 1;
  // When what was written is over, by the clock of the context.
  private double end;

  WebAudioDevice(int sampleRate, boolean mono) {
    this.sampleRate = sampleRate;
    channels = mono ? 1 : 2;
    context = newContext(sampleRate);
    resumeOnInput(context);
  }

  @JSBody(params = "sampleRate", script = "return new AudioContext({sampleRate: sampleRate});")
  private static native AudioContext newContext(int sampleRate);

  /** Browsers only let a page make sounds once the player has pressed a key or a button. */
  @JSBody(params = "context", script = """
    for (const type of ['keydown', 'pointerdown', 'touchend']) {
      window.addEventListener(type, () => {
        if (context.state !== 'running' && context.state !== 'closed') {
          context.resume();
        }
      }, true);
    }
    """)
  private static native void resumeOnInput(AudioContext context);

  @Override
  public void writeSamples(short[] samples, int offset, int numSamples) {
    int length = numSamples / channels;
    if (!context.getState().equals("running")) {
      // Not heard, but it takes its time.
      sleep((double) length / sampleRate);
      return;
    }
    end = Math.max(end, context.getCurrentTime());
    if (!isSilent(samples, offset, numSamples)) {
      AudioBuffer buffer = context.createBuffer(channels, length, sampleRate);
      for (int channel = 0; channel < channels; channel++) {
        Float32Array data = buffer.getChannelData(channel);
        for (int i = 0; i < length; i++) {
          data.set(i, samples[offset + i * channels + channel] * volume / Short.MAX_VALUE);
        }
      }
      AudioBufferSourceNode source = context.createBufferSource();
      source.setBuffer(buffer);
      source.connect(context.getDestination());
      source.start(end);
    }
    end += (double) length / sampleRate;
    if (end - context.getCurrentTime() > MAX_SECONDS_AHEAD) {
      sleep(end - context.getCurrentTime() - MIN_SECONDS_AHEAD);
    }
  }

  @Override
  public void writeSamples(float[] samples, int offset, int numSamples) {
    short[] converted = new short[numSamples];
    for (int i = 0; i < numSamples; i++) {
      converted[i] = (short) (Math.max(-1, Math.min(samples[offset + i], 1)) * Short.MAX_VALUE);
    }
    writeSamples(converted, 0, numSamples);
  }

  private static boolean isSilent(short[] samples, int offset, int numSamples) {
    for (int i = offset; i < offset + numSamples; i++) {
      if (samples[i] != 0) {
        return false;
      }
    }
    return true;
  }

  private static void sleep(double seconds) {
    try {
      Thread.sleep(Math.max(1, Math.round(seconds * 1000)));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public boolean isMono() {
    return channels == 1;
  }

  @Override
  public int getLatency() {
    return (int) (MAX_SECONDS_AHEAD * sampleRate);
  }

  @Override
  public void setVolume(float volume) {
    this.volume = volume;
  }

  @Override
  public void pause() {
    context.suspend();
  }

  @Override
  public void resume() {
    context.resume();
  }

  @Override
  public void dispose() {
    context.close();
  }
}
