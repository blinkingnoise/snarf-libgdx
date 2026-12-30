package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A level while it is played: what is where, and the ways through it. Things
 * can be taken from it, the {@link Level} it is made of stays as it is.
 * Coordinates are tiles, y up.
 */
final class Maze implements Disposable {

  /** A nest ("pit" in the original) and the direction out of it. */
  record Nest(int tileX, int tileY, MovingDirection direction) {
  }

  // The field with the border cells around it.
  private static final int WIDTH = 41;
  private static final int HEIGHT = 20;

  private final boolean[][] walls = new boolean[WIDTH][HEIGHT];
  // Everything but the hero.
  private final Level.Thing[][] things = new Level.Thing[WIDTH][HEIGHT];
  private final List<Nest> nests = new ArrayList<>();
  private final Texture wallTexture;
  private final TextureRegion wall;
  private final int startX;
  private final int startY;

  Maze(Level level) {
    wallTexture = level.wallTexture();
    wall = new TextureRegion(wallTexture);
    for (int row = 1; row <= Level.ROWS; row++) {
      for (int column = 1; column <= Level.COLUMNS; column++) {
        walls[column][Level.tileY(row)] = level.isWall(column, row);
        things[column][Level.tileY(row)] = level.thingAt(column, row);
      }
    }
    Level.Thing hero = level.hero();
    startX = hero.column();
    startY = Level.tileY(hero.row());
    remove(startX, startY);
    findNests();
  }

  /** The man's start position (item 0x30 in treasure[], MAIN.C:424-427). */
  int getStartX() {
    return startX;
  }

  int getStartY() {
    return startY;
  }

  /** The picture of the walls. */
  TextureRegion getWall() {
    return wall;
  }

  /**
   * The original's pitlist[]: row by row from the top, the order of the
   * mazes' treasure[] lists, which decides between equally near nests.
   */
  List<Nest> getNests() {
    return nests;
  }

  private void findNests() {
    for (int y = HEIGHT - 1; y >= 0; y--) {
      for (int x = 0; x < WIDTH; x++) {
        if (things[x][y] != null && things[x][y].item().isNest()) {
          nests.add(new Nest(x, y, things[x][y].item().direction));
        }
      }
    }
  }

  /** What is at a cell - treasure, a key, first aid, a lock, a nest or a teleport -, or null. */
  Level.Thing thingAt(int tileX, int tileY) {
    return isBorder(tileX, tileY) ? null : things[tileX][tileY];
  }

  /** Takes away what is at a cell, an open lock, too. */
  void remove(int tileX, int tileY) {
    things[tileX][tileY] = null;
  }

  /**
   * The original's border cells (field value -1): column 0 and the rows
   * above and below the maze - field rows 0 and 19 - plus everything
   * outside the map, where the original's field[] ends up in the next row's
   * column 0. Column 40, the hidden passage behind the right wall, is not
   * border.
   */
  boolean isBorder(int tileX, int tileY) {
    return tileX <= 0 || tileX >= WIDTH || tileY <= 0 || tileY >= HEIGHT - 1;
  }

  /**
   * Whether a plain wall or the border is at a cell. That is all that stops
   * a shot - move_shot() only tests for the plain wall value 1, never the
   * lock's 0x70 or a pit's 0x2x (MOVE.C:176-191).
   */
  boolean isWall(int tileX, int tileY) {
    return isBorder(tileX, tileY) || walls[tileX][tileY];
  }

  /**
   * Whether a Snarf can go to a cell, ported from legal_bug_move()
   * (MOVE.C:517-543): unlike the player, it is blocked by locks (it never
   * carries a key), nests and teleports, but not by what can be taken. The
   * original doesn't stop bugs at border cells either: they walk on into
   * them, off the screen and past the ends of field[]. That can't be
   * followed sensibly, so here the border stops them.
   */
  boolean isFree(int tileX, int tileY) {
    Level.Thing thing = thingAt(tileX, tileY);
    return !isWall(tileX, tileY) && (thing == null || !(thing.item() == Item.LOCK || thing.item().isNest() || thing.item().isTeleport()));
  }

  /** Whether a cell holds nothing at all. */
  boolean isEmpty(int tileX, int tileY) {
    return !isWall(tileX, tileY) && things[tileX][tileY] == null;
  }

  /**
   * Whether the man leaves the level going on from a cell, ported from
   * look_man_move() (MOVE.C:569-572): stepping onto a border cell (field
   * value -1) ends the level, except to the left, where the border is a
   * plain wall. In the levels of 1988 the only border cells within reach
   * are the ones around the hidden passage in column 40: to its right, above
   * and below it.
   */
  boolean isExit(int tileX, int tileY, MovingDirection direction) {
    return direction != MovingDirection.LEFT && isBorder(tileX + direction.dx, tileY + direction.dy);
  }

  /**
   * Whether the man can go to a cell in a direction. A teleport is closed but
   * for its opening, as in 2.60, and a locked door is open to him while he
   * carries a key (look_man_move(), MOVE.C:574-575).
   */
  boolean canManEnter(int tileX, int tileY, MovingDirection direction, boolean hasKey) {
    if (isWall(tileX, tileY)) {
      return false;
    }
    if (things[tileX][tileY] == null) {
      return true;
    }
    Item item = things[tileX][tileY].item();
    return !(item.isNest() || item == Item.LOCK && !hasKey || item.isTeleport() && item.direction != direction);
  }

  /**
   * The ways to a cell from everywhere, as bug_dir() finds them (mansub2,
   * MANDIR.ASM): for each cell the direction of the first step, null if
   * there is no way. They only lead over empty cells, treasure is in the way,
   * too; but a way may start on a cell that isn't empty.
   */
  MovingDirection[][] waysTo(int targetX, int targetY) {
    MovingDirection[][] ways = new MovingDirection[WIDTH][HEIGHT];
    Deque<int[]> open = new ArrayDeque<>();
    open.add(new int[]{targetX, targetY});
    while (!open.isEmpty()) {
      int[] cell = open.remove();
      for (MovingDirection direction : MovingDirection.values()) {
        int x = cell[0] + direction.dx;
        int y = cell[1] + direction.dy;
        if (x < 0 || y < 0 || x >= WIDTH || y >= HEIGHT || ways[x][y] != null || (x == targetX && y == targetY)) {
          continue;
        }
        ways[x][y] = direction.opposite();
        if (isEmpty(x, y)) {
          open.add(new int[]{x, y});
        }
      }
    }
    return ways;
  }

  /** Draws the frame, the walls and the things. */
  void draw(Batch batch, Sprites sprites) {
    sprites.drawFrame(batch);
    for (int x = 1; x < WIDTH; x++) {
      for (int y = 1; y < HEIGHT - 1; y++) {
        if (walls[x][y]) {
          batch.draw(wall, x, y, 1, 1);
        } else if (things[x][y] != null) {
          batch.draw(sprites.item(things[x][y].item()), x, y, 1, 1);
        }
      }
    }
  }

  @Override
  public void dispose() {
    wallTexture.dispose();
  }
}
