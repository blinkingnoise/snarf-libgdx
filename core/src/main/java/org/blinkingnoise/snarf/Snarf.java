package org.blinkingnoise.snarf;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.utils.ScreenUtils;

import java.io.File;
import java.util.Arrays;
import java.util.function.Supplier;

/**
 * {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms.
 */
public class Snarf extends Game {

  static final int TILE_SIZE = 16;

  final FileChooser fileChooser;
  SpriteBatch batch;
  Painter painter;
  Sprites sprites;
  EgaViewport viewport;
  HighScores highScores;
  PcSpeaker speaker;
  Settings settings;
  TouchControls touchControls;

  // What changeScreen() was asked for, otherwise null.
  private Supplier<Screen> nextScreen;
  private boolean oldScreenKept;
  // Whether the last touch or click was one of a finger.
  private boolean touchscreenUsed;

  /** @param fileChooser the platform's windows to choose files */
  public Snarf(FileChooser fileChooser) {
    this.fileChooser = fileChooser;
  }

  @Override
  public void create() {
    batch = new SpriteBatch();
    painter = new Painter();
    sprites = new Sprites();
    highScores = HighScores.load();
    settings = Settings.load();
    speaker = new PcSpeaker();

    // 41 tiles wide; 20 tiles tall for the playfield, 2 above it for the
    // status line and 1 below it for the bottom bar.
    viewport = new EgaViewport(41, 23, -1);

    touchscreenUsed |= Gdx.app.getType() == Application.ApplicationType.Android;
    touchControls = new TouchControls(this, touchscreenUsed);

    setScreen(new MainMenuScreen(this));
  }

  /**
   * libGDX doesn't tell a finger from a mouse button, so the platform does,
   * before each touch or click. Set before the start, the device has only a
   * touchscreen.
   */
  public void setTouchscreenUsed(boolean used) {
    touchscreenUsed = used;
  }

  boolean isTouchscreenUsed() {
    return touchscreenUsed;
  }

  /** Without buttons for the touchscreen, unless the screen asks for some when it is shown. */
  @Override
  public void setScreen(Screen screen) {
    touchControls.setPanel(TouchControls.Panel.NONE);
    super.setScreen(screen);
  }

  /**
   * A file or folder of the player, by its path in the home directory. A
   * browser doesn't have one, there it is in the database it keeps for the
   * page.
   */
  static FileHandle playerFile(String path) {
    return Gdx.files.isExternalStorageAvailable() ? Gdx.files.external(path) : Gdx.files.local(path);
  }

  /**
   * Goes on to another screen once this picture is done. Not at once, with
   * the key that is the reason: the character it types comes after it and is
   * not for the next screen.
   *
   * @param keepsOld whether the screen before is still needed; otherwise it is disposed of
   */
  void changeScreen(Supplier<Screen> next, boolean keepsOld) {
    if (nextScreen == null) {
      nextScreen = next;
      oldScreenKept = keepsOld;
    }
  }

  /**
   * Lets the screen draw. All of them do that with the same batch and
   * viewport, which gives the pixels their EGA shape (see EgaViewport).
   */
  @Override
  public void render() {
    ScreenUtils.clear(Color.BLACK);
    viewport.apply();
    batch.setProjectionMatrix(viewport.getCamera().combined);
    batch.begin();
    super.render();
    batch.end();
    HdpiUtils.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    touchControls.draw(batch);
    if (nextScreen != null) {
      Screen old = getScreen();
      speaker.silence();
      setScreen(nextScreen.get());
      nextScreen = null;
      if (!oldScreenKept) {
        old.dispose();
      }
    }
  }

  @Override
  public void resize(int width, int height) {
    touchControls.resize(width, height);
  }

  /**
   * Takes a character typed as one of the keys for the speed of the game: a
   * step down or up, with a click at the end of the range.
   *
   * @return whether it is one
   */
  boolean changeSpeed(char character) {
    int step = character == settings.getFasterKey() ? 1 : character == settings.getSlowerKey() ? -1 : 0;
    if (step != 0 && !settings.setSpeed(settings.getSpeed() + step)) {
      speaker.play(PcSpeaker.BEEP_CLICK);
    }
    return step != 0;
  }

  /** Files were dropped onto the window: levels to import, unless a game is on. */
  public void filesDropped(String[] files) {
    if (getScreen() instanceof FileTarget target) {
      target.filesDropped(Arrays.stream(files).map(File::new).toList());
    }
  }

  @Override
  public void dispose() {
    // This is the screen still showing, those before are disposed of already.
    if (getScreen() != null) {
      getScreen().dispose();
    }
    batch.dispose();
    painter.dispose();
    sprites.dispose();
    speaker.dispose();
  }
}
