package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A level as it is made: its walls and their look, what is on the field,
 * title and author. {@link TmxFormat} reads and writes it, the game plays it
 * as a {@link Maze}.
 * <p>
 * Columns and rows are those of the original's field, from 1 on, the first
 * row on top. A cell has a wall or a thing on it, never both. There is
 * exactly one hero; as whatever is put on his cell replaces him, he has to be
 * put last where a level is read.
 */
final class Level {

  static final int ROWS = 18;
  /** The last one is the hidden passage behind the right wall, which has no walls itself. */
  static final int COLUMNS = 40;
  static final int NAME_LENGTH = 24;

  private static final int TILE = Snarf.TILE_SIZE;
  // Where the outer wall of an empty level is open.
  private static final int EXIT_ROW = 10;

  /** Something on a cell; for a teleport also the cell it leads to, for others that is their own. */
  record Thing(Item item, int column, int row, int destinationColumn, int destinationRow) {

    Thing(Item item, int column, int row) {
      this(item, column, row, column, row);
    }

    Thing {
      if (column < 1 || column > COLUMNS || row < 1 || row > ROWS) {
        throw new IllegalArgumentException("not on the field: column " + column + ", row " + row);
      }
    }

    Thing leadingTo(int newColumn, int newRow) {
      return new Thing(item, column, row, newColumn, newRow);
    }
  }

  private String name = "";
  private String author = "";
  // The colour slot of each pixel of the wall image, row by row.
  private final byte[] image = new byte[TILE * TILE];
  // By column and row.
  private final boolean[][] walls = new boolean[COLUMNS + 1][ROWS + 1];
  private final Thing[][] things = new Thing[COLUMNS + 1][ROWS + 1];

  /** An empty field with just the hero. */
  Level() {
    put(new Thing(Item.HERO, 2, 2));
  }

  Level copy() {
    Level copy = new Level();
    copy.name = name;
    copy.author = author;
    copy.setImage(this);
    for (int column = 0; column <= COLUMNS; column++) {
      copy.walls[column] = walls[column].clone();
      copy.things[column] = things[column].clone();
    }
    return copy;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Level level && name.equals(level.name) && author.equals(level.author)
      && Arrays.equals(image, level.image) && Arrays.deepEquals(walls, level.walls)
      && Arrays.deepEquals(things, level.things);
  }

  @Override
  public int hashCode() {
    return 31 * Arrays.deepHashCode(walls) + Arrays.hashCode(image);
  }

  // --- Title and author ---

  String getName() {
    return name;
  }

  void setName(String name) {
    this.name = clean(name);
  }

  String getAuthor() {
    return author;
  }

  void setAuthor(String author) {
    this.author = clean(author);
  }

  /** In the files of others there can be anything. */
  private static String clean(String text) {
    String line = text.replaceAll("\\p{Cc}", " ").strip();
    return line.substring(0, Math.min(line.length(), NAME_LENGTH)).strip();
  }

  // --- The field ---

  boolean isWall(int column, int row) {
    return walls[column][row];
  }

  /** Puts a wall on a cell in place of what is there, or takes it away. */
  void setWall(int column, int row, boolean wall) {
    walls[column][row] = wall;
    if (wall) {
      things[column][row] = null;
    }
  }

  Thing thingAt(int column, int row) {
    return things[column][row];
  }

  /** Puts something on its cell in place of what is there; the hero is moved. */
  void put(Thing thing) {
    if (thing.item == Item.HERO) {
      Thing hero = hero();
      if (hero != null) {
        things[hero.column][hero.row] = null;
      }
    }
    walls[thing.column][thing.row] = false;
    things[thing.column][thing.row] = thing;
  }

  /** Leaves a cell with nothing on it. */
  void remove(int column, int row) {
    walls[column][row] = false;
    things[column][row] = null;
  }

  /** Everything on the field, row by row. */
  List<Thing> things() {
    List<Thing> all = new ArrayList<>();
    for (int row = 1; row <= ROWS; row++) {
      for (int column = 1; column <= COLUMNS; column++) {
        if (things[column][row] != null) {
          all.add(things[column][row]);
        }
      }
    }
    return all;
  }

  Thing hero() {
    return things().stream().filter(thing -> thing.item == Item.HERO).findFirst().orElse(null);
  }

  /**
   * Leaves only the outer walls - rows 1 and 18 and columns 1 and 39 - with
   * a way out on the right, and the hero, where he is unless a wall comes
   * there.
   */
  void clear() {
    Thing hero = hero();
    boolean inWall = hero.column == 1 || hero.column >= COLUMNS - 1 || hero.row == 1 || hero.row == ROWS;
    for (int row = 1; row <= ROWS; row++) {
      for (int column = 1; column <= COLUMNS; column++) {
        remove(column, row);
        setWall(column, row, column < COLUMNS && (row == 1 || row == ROWS || column == 1 || column == COLUMNS - 1));
      }
    }
    setWall(COLUMNS - 1, EXIT_ROW, false);
    put(inWall ? new Thing(Item.HERO, 2, 2) : hero);
  }

  /** The points of all the treasure, for the editor's limit. */
  int treasurePoints() {
    return things().stream().mapToInt(thing -> thing.item.points).sum();
  }

  int countNests() {
    return (int) things().stream().filter(thing -> thing.item.isNest()).count();
  }

  /** Field row (1-18, down) to tile y (up), and back. */
  static int tileY(int row) {
    return ROWS + 1 - row;
  }

  // --- The wall image ---

  /** The colour slot of a pixel of the wall image. */
  int pixel(int x, int y) {
    return image[y * TILE + x];
  }

  void setPixel(int x, int y, int color) {
    image[y * TILE + x] = (byte) color;
  }

  /** Takes over the wall image of another level. */
  void setImage(Level other) {
    System.arraycopy(other.image, 0, image, 0, image.length);
  }

  /** Takes the wall image from a picture, each pixel matched to the nearest colour slot. */
  void setImage(Pixmap picture, int left, int top) {
    for (int y = 0; y < TILE; y++) {
      for (int x = 0; x < TILE; x++) {
        setPixel(x, y, Ega.nearestSlot(new Color(picture.getPixel(left + x, top + y))));
      }
    }
  }

  /** The wall image in colour, as the game draws it; the caller disposes of it. */
  Pixmap wallPixmap() {
    Pixmap pixmap = new Pixmap(TILE, TILE, Pixmap.Format.RGBA8888);
    for (int y = 0; y < TILE; y++) {
      for (int x = 0; x < TILE; x++) {
        pixmap.drawPixel(x, y, Color.rgba8888(Ega.slot(pixel(x, y))));
      }
    }
    return pixmap;
  }

  /** The same as a texture. */
  Texture wallTexture() {
    Pixmap pixmap = wallPixmap();
    Texture texture = new Texture(pixmap);
    pixmap.dispose();
    return texture;
  }
}
