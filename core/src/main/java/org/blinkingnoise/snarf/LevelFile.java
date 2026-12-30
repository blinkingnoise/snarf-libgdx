package org.blinkingnoise.snarf;

import java.nio.charset.StandardCharsets;

/**
 * Reads the levels of version 2.60, its SNARFLEV.nnn files (snarf.exe 0:3cd0,
 * 0:6250): name and author (24 bytes each), 4 words (always 4, 1, 16, 16),
 * the wall image (16 rows of 4 planes - colour bits 0-3 - of 2 bytes, most
 * significant bit leftmost; colours are colour slots), the walls (field rows
 * 1-18 of 5 bytes, field columns 1-40, most significant bit first) and the
 * objects, ending with a 0 word. An object is its item, 0, its field row and
 * column; a teleport has two more words, the pixel position it takes the
 * hero to.
 */
final class LevelFile {

  private static final int TILE = Snarf.TILE_SIZE;
  private static final int IMAGE_BYTES = 128;
  // The wall image's colour planes, 1, its width and height.
  private static final int[] HEADER_WORDS = {4, 1, TILE, TILE};
  private static final int HEADER_BYTES = 2 * Level.NAME_LENGTH + 2 * HEADER_WORDS.length;
  private static final int WALLS_START = HEADER_BYTES + IMAGE_BYTES;
  private static final int THINGS_START = WALLS_START + Level.ROWS * 5;

  private LevelFile() {
  }

  /** Whether a file's content is such a level: long enough, and with the 4 words all of them have. */
  static boolean isLevel(byte[] data) {
    if (data.length < THINGS_START) {
      return false;
    }
    for (int i = 0; i < HEADER_WORDS.length; i++) {
      if (word(data, 2 * Level.NAME_LENGTH + 2 * i) != HEADER_WORDS[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * Reads a level the way 2.60 does: objects with a second byte other than
   * 0 or outside the field are skipped, as are items it doesn't know.
   *
   * @param data one {@link #isLevel} accepts
   */
  static Level read(byte[] data) {
    Level level = new Level();
    // Where he is if the file doesn't have him.
    Level.Thing hero = level.hero();
    level.setName(text(data, 0));
    level.setAuthor(text(data, Level.NAME_LENGTH));
    for (int y = 0; y < TILE; y++) {
      for (int x = 0; x < TILE; x++) {
        int color = 0;
        for (int plane = 0; plane < 4; plane++) {
          color |= bit(data, HEADER_BYTES + y * 8 + plane * 2, x) << plane;
        }
        level.setPixel(x, y, color);
      }
    }
    for (int row = 1; row <= Level.ROWS; row++) {
      for (int column = 1; column < Level.COLUMNS; column++) {
        level.setWall(column, row, bit(data, WALLS_START + (row - 1) * 5, column - 1) != 0);
      }
    }
    readThings(data, level, hero);
    return level;
  }

  private static void readThings(byte[] data, Level level, Level.Thing hero) {
    int i = THINGS_START;
    while (i + 4 <= data.length && word(data, i) != 0) {
      Item item = data[i + 1] == 0 ? item(data[i] & 0xff) : null;
      int row = data[i + 2] & 0xff;
      int column = data[i + 3] & 0xff;
      i += 4;
      if (item == null || row < 1 || row > Level.ROWS || column < 1 || column > Level.COLUMNS) {
        continue;
      }
      Level.Thing thing = new Level.Thing(item, column, row);
      if (item.isTeleport()) {
        if (i + 4 > data.length) {
          break;
        }
        // The cell x = (column - 1) * 16, y = row * 16 - 8 stands for.
        thing = thing.leadingTo((short) word(data, i) / TILE + 1, ((short) word(data, i + 2) + 8) / TILE);
        i += 4;
      }
      if (item == Item.HERO) {
        hero = thing;
      } else {
        level.put(thing);
      }
    }
    // Last, so that nothing takes his place.
    level.put(hero);
  }

  private static Item item(int code) {
    return switch (code) {
      case 0x10 -> Item.TELEPORT_DOWN;
      case 0x11 -> Item.TELEPORT_UP;
      // Only former versions of this game wrote these two, 2.60 doesn't know them.
      case 0x12 -> Item.TELEPORT_RIGHT;
      case 0x13 -> Item.TELEPORT_LEFT;
      // Nests by their exit: right, up, left, down.
      case 0x20, 0x21, 0x22, 0x23 -> Item.nest(MovingDirection.values()[code - 0x20]);
      case 0x30 -> Item.HERO;
      case 0x40 -> Item.CROWN;
      case 0x41 -> Item.RING_10;
      case 0x42 -> Item.RING_5;
      case 0x43 -> Item.RING_1;
      case 0x60 -> Item.KEY;
      case 0x70, 0x71 -> Item.LOCK;
      case 0x80 -> Item.FIRST_AID;
      default -> null;
    };
  }

  private static int word(byte[] data, int at) {
    return (data[at] & 0xff) | (data[at + 1] & 0xff) << 8;
  }

  /** A bit from a byte on, 0 being its most significant one. */
  private static int bit(byte[] data, int at, int index) {
    return data[at + index / 8] >> (7 - index % 8) & 1;
  }

  /** A name: up to the closing NUL, whatever follows it. */
  private static String text(byte[] data, int start) {
    int end = start;
    while (end < start + Level.NAME_LENGTH && data[end] != 0) {
      end++;
    }
    return new String(data, start, end - start, StandardCharsets.ISO_8859_1);
  }
}
