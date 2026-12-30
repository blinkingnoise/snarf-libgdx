package org.blinkingnoise.snarf;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.viewport.FitViewport;

/**
 * A {@link FitViewport} that shows the world with the pixel shape of the
 * original: EGA's 640x350 pixels filled a 4:3 monitor, so each pixel was
 * about 1.37 times as high as wide. The world keeps its size (and square
 * units for the game logic); only the area it is fitted into on the screen
 * is that much taller.
 * <p>
 * The visible area may start below y = 0, so there is room under the
 * playfield for the original's bottom bar.
 */
public class EgaViewport extends FitViewport {

  // (640 / 350) / (4 / 3): pixel height per pixel width on the monitor.
  public static final float PIXEL_ASPECT = (640f / 350f) / (4f / 3f);

  private final float bottom;
  // Screen pixels to keep free on the left and on the right, and below.
  private int freeSides;
  private int freeBottom;

  /** Shows x from 0 to worldWidth and y from bottom to bottom + worldHeight. */
  public EgaViewport(float worldWidth, float worldHeight, float bottom) {
    super(worldWidth, worldHeight);
    this.bottom = bottom;
  }

  /** Keeps room for something else on the screen, from the next update on: on both sides, and below. */
  void reserve(int sides, int below) {
    freeSides = sides;
    freeBottom = below;
  }

  /** The width of the visible area on the screen by its height. */
  float aspectRatio() {
    return getWorldWidth() / (getWorldHeight() * PIXEL_ASPECT);
  }

  @Override
  public void apply(boolean centerCamera) {
    super.apply(centerCamera);
    if (centerCamera) {
      getCamera().position.set(getWorldWidth() / 2, bottom + getWorldHeight() / 2, 0);
      getCamera().update();
    }
  }

  @Override
  public void update(int screenWidth, int screenHeight, boolean centerCamera) {
    Vector2 scaled = Scaling.fit.apply(getWorldWidth(), getWorldHeight() * PIXEL_ASPECT,
      screenWidth - 2 * freeSides, screenHeight - freeBottom);
    int viewportWidth = Math.round(scaled.x);
    int viewportHeight = Math.round(scaled.y);
    setScreenBounds((screenWidth - viewportWidth) / 2, freeBottom + (screenHeight - freeBottom - viewportHeight) / 2,
      viewportWidth, viewportHeight);
    apply(centerCamera);
  }
}
