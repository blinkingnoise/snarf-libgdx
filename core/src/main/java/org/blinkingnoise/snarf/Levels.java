package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds, loads and saves the levels: the 10 of 1988 and those of the player.
 * <p>
 * All are Tiled maps, levelNN.tmx files (see {@link TmxFormat}), those of the
 * player in ~/.snarf, made with the level editor; one has the place of the
 * shipped level of its number. The SNARFLEV.nnn files of version 2.60 that are
 * there, too, are read but never written: such a level is saved as a map.
 */
final class Levels {

  /** How many levels come with the game. */
  static final int SHIPPED = 10;
  /** 2.60 has three digits for the number of a level. */
  static final int MAX_NUMBER = 999;

  private static final String FOLDER = ".snarf";
  private static final Pattern LEVEL_FILE = Pattern.compile("level(\\d\\d|[1-9]\\d\\d)\\.tmx|SNARFLEV\\.(\\d{3})",
    Pattern.CASE_INSENSITIVE);
  // 2.60 has 20 levels built in, so that is where its own ones start.
  private static final int FIRST_NEW_LEVEL = 21;

  private Levels() {
  }

  /**
   * A level there is, already loaded, so it doesn't matter what becomes of
   * its file.
   *
   * @param own whether it is a file in ~/.snarf, not one that is shipped
   */
  record Entry(int number, Level level, boolean own) {

    String name() {
      return level.getName();
    }

    String author() {
      return level.getAuthor();
    }
  }

  /** All levels there are, in the order of their numbers, which they are played in. */
  static List<Entry> all() {
    SortedSet<Integer> numbers = new TreeSet<>();
    for (int number = 1; number <= SHIPPED; number++) {
      numbers.add(number);
    }
    for (FileHandle file : Snarf.playerFile(FOLDER).list()) {
      if (numberOf(file.name()) > 0) {
        numbers.add(numberOf(file.name()));
      }
    }
    List<Entry> levels = new ArrayList<>();
    for (int number : numbers) {
      Level own = own(number);
      if (own != null) {
        levels.add(new Entry(number, own, true));
      } else if (isShipped(number)) {
        levels.add(new Entry(number, shipped(number), false));
      }
    }
    return levels;
  }

  /** The level of the player with a number, null if there is none or its file is of no use. */
  private static Level own(int number) {
    for (FileHandle file : files(number)) {
      if (!file.exists()) {
        continue;
      }
      try {
        return read(file.readBytes());
      } catch (IOException | GdxRuntimeException e) {
        Gdx.app.error("Levels", file + " can't be read, ignored", e);
      }
    }
    return null;
  }

  /**
   * Reads a level from what is in its file, a map or a level of 2.60.
   *
   * @throws IOException if it is neither
   */
  static Level read(byte[] data) throws IOException {
    return LevelFile.isLevel(data) ? LevelFile.read(data) : TmxFormat.read(data);
  }

  /** A level that comes with the game, from 1 to {@link #SHIPPED}. */
  static Level shipped(int number) {
    try {
      return TmxFormat.read(Gdx.files.internal(fileName(number)).readBytes());
    } catch (IOException e) {
      throw new GdxRuntimeException(fileName(number), e);
    }
  }

  /** An empty level with the walls of the first one. */
  static Level newLevel() {
    Level level = new Level();
    level.clear();
    level.setImage(shipped(1));
    return level;
  }

  static boolean isShipped(int number) {
    return number >= 1 && number <= SHIPPED;
  }

  /** Whether there is a file of the player for a number, also one that can't be read. */
  static boolean hasFile(int number) {
    return files(number).stream().anyMatch(FileHandle::exists);
  }

  static boolean isTaken(int number) {
    return isShipped(number) || hasFile(number);
  }

  /** The next number for a new level, 0 if there is none left. */
  static int nextFree() {
    for (int number = FIRST_NEW_LEVEL; number <= MAX_NUMBER; number++) {
      if (!isTaken(number)) {
        return number;
      }
    }
    return 0;
  }

  /** The name of a level's file. */
  static String fileName(int number) {
    return String.format(Locale.ROOT, "level%02d.tmx", number);
  }

  /** The number in the name of a level's file, 0 if it is named otherwise. */
  static int numberOf(String fileName) {
    Matcher name = LEVEL_FILE.matcher(fileName);
    return name.matches() ? Integer.parseInt(name.group(1) != null ? name.group(1) : name.group(2)) : 0;
  }

  /**
   * Where the player's level with a number is, the first one counts. 2.60
   * came on DOS disks, its files are often in lower case.
   */
  private static List<FileHandle> files(int number) {
    FileHandle folder = Snarf.playerFile(FOLDER);
    String original = String.format(Locale.ROOT, "SNARFLEV.%03d", number);
    return List.of(folder.child(fileName(number)), folder.child(original), folder.child(original.toLowerCase(Locale.ROOT)));
  }

  /**
   * Saves a level under a number. What was there before is only replaced
   * once the new file is complete.
   */
  static void save(int number, Level level) throws IOException {
    FileHandle newFile = Snarf.playerFile(FOLDER).child("level.tmp");
    try {
      newFile.writeBytes(TmxFormat.write(level), false);
      newFile.moveTo(files(number).get(0));
    } catch (GdxRuntimeException e) {
      throw new IOException(e);
    } finally {
      newFile.delete();
    }
  }

  /**
   * Deletes the files of a level; a shipped one of its number is back then.
   *
   * @return whether it is gone
   */
  static boolean delete(int number) {
    files(number).forEach(FileHandle::delete);
    return !hasFile(number);
  }
}
