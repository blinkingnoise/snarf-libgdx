package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.g2d.Batch;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * Player state, ported from the original {@code mantype}/{@code move_man}
 * (MOVE.C). It only ever advances in fixed {@link #STEP_PX} steps, one per
 * game tick, mirroring the original's MANJMP=4 behaviour instead of
 * continuous, deltaTime-scaled movement.
 */
public class Player extends GridObject {

  public static final int STEP_PX = 4;
  private static final int DRAW_OFFSET_X_PX = 3;

  private MovingDirection direction = MovingDirection.RIGHT;
  private MovingDirection nextDirection;
  // newmandir holds either a direction or the stop flag, so setting one
  // replaces the other.
  private boolean stopRequested = false;
  private boolean stopped = true;
  private boolean hasKey = false;
  // The original draws the man with XOR (show_man()), so every extra
  // show_man() call toggles him on/off - used for the death blink.
  private boolean visible = true;

  public Player() {
    super(0, 0);
  }

  /**
   * Ported from show_man() (MOVE.C:18-24). The frames of man[], here
   * player.png, are picked as: +4 when facing right or up (the stop flag is
   * masked off, so a standing man keeps facing his last direction), +2 when
   * carrying the key, +1 for the second walking phase, which alternates every
   * 4 pixels of movement. The man is drawn 3 pixels right of his cell.
   */
  void draw(Batch batch, Sprites sprites) {
    if (!visible) {
      return;
    }
    boolean facingRightOrUp = direction == MovingDirection.RIGHT || direction == MovingDirection.UP;
    int regionIndex = (facingRightOrUp ? 4 : 0) + (hasKey ? 2 : 0) + (((x | y) & 4) != 0 ? 1 : 0);
    batch.draw(sprites.player[regionIndex], (x + DRAW_OFFSET_X_PX) / (float) TILE_SIZE, y / (float) TILE_SIZE, 1, 1);
  }

  public void step() {
    move(direction, STEP_PX);
  }

  public void setPositionInTiles(int tileX, int tileY) {
    this.x = tileX * TILE_SIZE;
    this.y = tileY * TILE_SIZE;
  }

  public MovingDirection getDirection() {
    return direction;
  }

  public void setDirection(final MovingDirection direction) {
    this.direction = direction;
  }

  public MovingDirection getNextDirection() {
    return nextDirection;
  }

  public void setNextDirection(final MovingDirection nextDirection) {
    this.nextDirection = nextDirection;
    this.stopRequested = false;
  }

  /** Stops the man at the next cell boundary. */
  public void requestStop() {
    this.nextDirection = null;
    this.stopRequested = true;
  }

  public boolean isStopRequested() {
    return stopRequested;
  }

  public boolean isStopped() {
    return stopped;
  }

  public void setStopped(final boolean stopped) {
    this.stopped = stopped;
  }

  public boolean hasKey() {
    return hasKey;
  }

  public void setHasKey(final boolean hasKey) {
    this.hasKey = hasKey;
  }

  public void toggleVisible() {
    this.visible = !visible;
  }
}
