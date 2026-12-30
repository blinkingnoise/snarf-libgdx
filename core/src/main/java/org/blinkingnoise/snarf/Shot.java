package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.g2d.Batch;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * Shot state, ported from {@code shottype}/{@code move_shot()} (MOVE.C:168-221).
 * Moves twice as fast as the player (SHOTJMP=8 vs MANJMP=4) and, like
 * {@link Player}, only checks for obstacles while grid-aligned.
 */
public class Shot extends GridObject {

  public static final int STEP_PX = 8;
  public static final int SIZE_PX = 8;

  // show_shot() draws the 8x8 sprite at (x+5, y-5) in the original's
  // upside-down coordinates (MOVE.C:27-30), i.e. 5px from the left and 3px
  // from the bottom of the 16x16 cell.
  private static final int DRAW_OFFSET_X_PX = 5;
  private static final int DRAW_OFFSET_Y_PX = 3;

  private final MovingDirection direction;

  public Shot(int tileX, int tileY, MovingDirection direction) {
    super(tileX * TILE_SIZE, tileY * TILE_SIZE);
    this.direction = direction;
  }

  public void step() {
    move(direction, STEP_PX);
  }

  public MovingDirection getDirection() {
    return direction;
  }

  void draw(Batch batch, Sprites sprites) {
    batch.draw(sprites.shots[direction.ordinal()], (x + DRAW_OFFSET_X_PX) / (float) TILE_SIZE,
      (y + DRAW_OFFSET_Y_PX) / (float) TILE_SIZE, SIZE_PX / (float) TILE_SIZE, SIZE_PX / (float) TILE_SIZE);
  }
}
