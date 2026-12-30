package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * Something that moves over the field. Its position is kept in whole pixels
 * (16 per tile, y up) and only ever advances in fixed steps, as in the
 * original; most decisions are only made on a cell, when both coordinates
 * are multiples of the tile size.
 */
public abstract class GridObject {

  protected int x;
  protected int y;

  protected GridObject(int x, int y) {
    this.x = x;
    this.y = y;
  }

  protected final void move(MovingDirection direction, int pixels) {
    x += direction.dx * pixels;
    y += direction.dy * pixels;
  }

  public boolean isAlignedToGrid() {
    return x % TILE_SIZE == 0 && y % TILE_SIZE == 0;
  }

  public int getX() {
    return x;
  }

  public int getY() {
    return y;
  }

  public int getTileX() {
    return x / TILE_SIZE;
  }

  public int getTileY() {
    return y / TILE_SIZE;
  }

  /** Draws a picture of one tile's size where the object is. */
  public void draw(Batch batch, TextureRegion region) {
    batch.draw(region, x / (float) TILE_SIZE, y / (float) TILE_SIZE, 1, 1);
  }
}
