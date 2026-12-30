package org.blinkingnoise.snarf.web;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.AudioDevice;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplication;
import com.github.xpenatan.gdx.teavm.backends.web.WebApplicationConfiguration;
import com.github.xpenatan.gdx.teavm.backends.web.WebWindowListener;
import com.github.xpenatan.gdx.teavm.backends.web.filesystem.FileData;
import com.github.xpenatan.gdx.teavm.backends.web.webaudio.howler.HowlTeaAudio;
import org.blinkingnoise.snarf.Snarf;
import org.teavm.jso.JSBody;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Launches the web application. */
public final class WebLauncher {

  // What the game or its editor needs and the browser would take for itself, F5 to load the page again.
  private static final int[] KEYS = {
    Input.Keys.F1, Input.Keys.F2, Input.Keys.F3, Input.Keys.F4, Input.Keys.F5, Input.Keys.F8,
    Input.Keys.LEFT, Input.Keys.RIGHT, Input.Keys.UP, Input.Keys.DOWN,
    Input.Keys.PAGE_UP, Input.Keys.PAGE_DOWN, Input.Keys.HOME, Input.Keys.END,
  };

  private WebLauncher() {
  }

  public static void main(String[] args) {
    WebApplicationConfiguration configuration = new WebApplicationConfiguration();
    // As large as the page.
    configuration.width = 0;
    configuration.height = 0;
    configuration.usePhysicalPixels = true;
    // The browser's database with the levels, high scores and settings.
    configuration.localStoragePrefix = "snarf";

    Snarf game = new Snarf(new BrowserFileChooser()) {
      @Override
      public void create() {
        for (int key : KEYS) {
          Gdx.input.setCatchKey(key, true);
        }
        Gdx.audio = new HowlTeaAudio() {
          @Override
          public AudioDevice newAudioDevice(int samplingRate, boolean isMono) {
            return new WebAudioDevice(samplingRate, isMono);
          }
        };
        super.create();
      }
    };
    configuration.windowListener = new WebWindowListener() {
      @Override
      public void filesDropped(FileData[] files) {
        List<String> paths = new ArrayList<>();
        for (FileData file : files) {
          File copy = BrowserFileChooser.copy(file.getPath(), file.getBytes());
          if (copy != null) {
            paths.add(copy.getPath());
          }
        }
        game.filesDropped(paths.toArray(new String[0]));
      }
    };
    new WebApplication(game, configuration);
    reloadOnReturn();
  }

  /**
   * The game ends when the page is left. Going back to it, the browser may
   * show the page as it was, with the game that has ended: starts it anew.
   */
  @JSBody(script = "window.addEventListener('pageshow', function(e) { if (e.persisted) location.reload(); });")
  private static native void reloadOnReturn();
}
