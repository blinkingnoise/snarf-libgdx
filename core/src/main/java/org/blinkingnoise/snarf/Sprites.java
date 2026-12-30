package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

import java.util.Arrays;

/**
 * The pictures of the game: everything that moves - man[], shot[], bug1[]
 * and bang[] from SNARF.H - and the things in the levels.
 */
final class Sprites implements Disposable {

  // The tiles of the frame in map.png, from 1 on, row by row.
  private static final int FRAME_LEFT = 29;
  private static final int FRAME_RIGHT = 30;
  private static final int FRAME_TOP_LEFT = 31;
  private static final int FRAME_BOTTOM_LEFT = 32;
  private static final int FRAME_BOTTOM_RIGHT = 33;
  private static final int FRAME_TOP_RIGHT = 34;
  private static final int FRAME_TOP = 35;
  private static final int FRAME_BOTTOM = 36;

  private final Array<Texture> textures = new Array<>();
  final TextureRegion[] player = load("player.png", Snarf.TILE_SIZE);
  // One 8x8 frame per direction.
  final TextureRegion[] shots = load("shot.png", Shot.SIZE_PX);
  final TextureRegion[] bugs = load("bug.png", Snarf.TILE_SIZE);
  final TextureRegion[] bangs = load("bang.png", Snarf.TILE_SIZE);
  private final TextureRegion[] tiles = load("map.png", Snarf.TILE_SIZE);

  /** The pictures in a file, row by row. */
  private TextureRegion[] load(String file, int size) {
    Texture texture = new Texture(file);
    textures.add(texture);
    return Arrays.stream(TextureRegion.split(texture, size, size)).flatMap(Arrays::stream).toArray(TextureRegion[]::new);
  }

  /** The picture of what is on a field; the hero is one of {@link #player}. */
  TextureRegion item(Item item) {
    return tiles[item.tile - 1];
  }

  /** The tile of the frame around the playfield at a cell, 0 if there is none. */
  static int frameTile(int x, int y) {
    boolean top = y == 19;
    boolean bottom = y == 0;
    if (x == 0) {
      return top ? FRAME_TOP_LEFT : bottom ? FRAME_BOTTOM_LEFT : FRAME_LEFT;
    }
    if (x == 40) {
      return top ? FRAME_TOP_RIGHT : bottom ? FRAME_BOTTOM_RIGHT : FRAME_RIGHT;
    }
    return top ? FRAME_TOP : bottom ? FRAME_BOTTOM : 0;
  }

  /** Draws the frame around the playfield. */
  void drawFrame(Batch batch) {
    for (int x = 0; x <= 40; x++) {
      for (int y = 0; y <= 19; y++) {
        int tile = frameTile(x, y);
        if (tile != 0) {
          batch.draw(tiles[tile - 1], x, y, 1, 1);
        }
      }
    }
  }

  @Override
  public void dispose() {
    for (Texture texture : textures) {
      texture.dispose();
    }
  }
}
