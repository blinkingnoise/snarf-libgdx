package org.blinkingnoise.snarf;

/**
 * Turns the time that has passed into steps of a fixed length, independent
 * of rendering speed: {@link #update} may run none, one or several of them.
 * <p>
 * There are the ticks of the DOS timer (~18.2 Hz, INT 1Ch, see
 * DISPIO.ASM/take_timer), which all waiting goes by, and the frames of the
 * game. In 1988 that was the same; here the speed of the game
 * can be set, in tenths of the original one.
 */
public class GameClock {

  public static final int MIN_SPEED = 1;
  public static final int NORMAL_SPEED = 10;
  public static final int MAX_SPEED = 20;

  static final float TICK_SECONDS = 1 / 18.2f;
  // A longer gap between two updates - the computer slept, the window was
  // dragged - is not caught up on: the game stood still.
  private static final float MAX_DELTA_SECONDS = 0.25f;

  private float tickTime = 0f;
  private float frameTime = 0f;

  /**
   * @param speed   how many frames there are to 10 ticks
   * @param onTick  runs once per timer tick, before the frames
   * @param onFrame runs once per game frame
   */
  public void update(float delta, int speed, Runnable onTick, Runnable onFrame) {
    float time = Math.min(delta, MAX_DELTA_SECONDS);
    tickTime += time;
    while (tickTime >= TICK_SECONDS) {
      tickTime -= TICK_SECONDS;
      onTick.run();
    }
    frameTime += time * speed / NORMAL_SPEED;
    while (frameTime >= TICK_SECONDS) {
      frameTime -= TICK_SECONDS;
      onFrame.run();
    }
  }
}
