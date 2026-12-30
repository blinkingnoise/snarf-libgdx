package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Levels as files to pass on: one the way the game keeps it, as a Tiled map,
 * or several of these in a ZIP file. The SNARFLEV.nnn files of version 2.60
 * can be imported, too, and become maps. What a file is goes by what is in it,
 * its name only tells the number a level had.
 * <p>
 * An import never replaces anything: a level whose number is in use gets
 * the next free one, and one that is there already is left out.
 */
final class LevelExchange {

  static final String PACK_NAME = "snarf-levels.zip";
  // Far more than any level has.
  private static final int MAX_LEVEL_BYTES = 1 << 20;

  /** A level found in a file, and the number in the file's name, 0 if there is none. */
  private record Found(int number, Level level) {
  }

  /**
   * What became of an import.
   *
   * @param added    the numbers the new levels got, in order
   * @param known    how many were there already
   * @param unusable how many files are no levels
   * @param unsaved  how many could not be saved, or found no free number
   */
  record Result(List<Integer> added, int known, int unusable, int unsaved) {

    /** In words, for the player; short, as there is only one line for it. */
    String describe() {
      StringBuilder text = new StringBuilder();
      if (added.size() == 1) {
        text.append("Imported as level ").append(added.get(0)).append(". ");
      } else if (!added.isEmpty()) {
        text.append("Imported ").append(added.size()).append(" levels, the first as ").append(added.get(0)).append(". ");
      }
      if (known > 0) {
        text.append("Here already: ").append(known).append(". ");
      }
      if (unusable > 0) {
        text.append("Not a level: ").append(unusable).append(". ");
      }
      if (unsaved > 0) {
        text.append("Not saved: ").append(unsaved).append(". ");
      }
      return text.isEmpty() ? "There is no level in it." : text.toString().trim();
    }
  }

  private final List<Found> found = new ArrayList<>();
  // For the result.
  private final List<Integer> added = new ArrayList<>();
  private int known;
  private int unusable;
  private int unsaved;

  private final FileChooser fileChooser;

  private LevelExchange(FileChooser fileChooser) {
    this.fileChooser = fileChooser;
  }

  // --- Export ---

  /** Several levels as a ZIP file. */
  static byte[] pack(List<Levels.Entry> levels) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      for (Levels.Entry level : levels) {
        zip.putNextEntry(new ZipEntry(Levels.fileName(level.number())));
        zip.write(TmxFormat.write(level.level()));
        zip.closeEntry();
      }
    }
    return bytes.toByteArray();
  }

  // --- Import ---

  /** Takes over the levels in files, whether levels or ZIP files with some. */
  static Result importFiles(List<File> files, FileChooser fileChooser) {
    LevelExchange exchange = new LevelExchange(fileChooser);
    for (File file : files) {
      try {
        exchange.read(file);
      } catch (IOException e) {
        Gdx.app.error("LevelExchange", "reading " + file, e);
        exchange.unusable++;
      }
    }
    return exchange.save();
  }

  private void read(File file) throws IOException {
    byte[] content;
    try (InputStream in = new FileInputStream(file)) {
      content = in.readNBytes(MAX_LEVEL_BYTES + 1);
    }
    // How a ZIP file starts, the second one if there is nothing in it.
    if (startsWith(content, 'P', 'K', 3, 4) || startsWith(content, 'P', 'K', 5, 6)) {
      readPack(file);
    } else {
      add(file.getName(), content);
    }
  }

  private static boolean startsWith(byte[] content, int... start) {
    for (int i = 0; i < start.length; i++) {
      if (i >= content.length || content[i] != start[i]) {
        return false;
      }
    }
    return true;
  }

  private void readPack(File file) throws IOException {
    try (ZipFile zip = fileChooser.openZip(file)) {
      for (ZipEntry entry : Collections.list(zip.entries())) {
        String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
        // macOS adds hidden files to what it packs.
        if (entry.isDirectory() || name.startsWith(".")) {
          continue;
        }
        try (InputStream in = zip.getInputStream(entry)) {
          add(name, in.readNBytes(MAX_LEVEL_BYTES + 1));
        }
      }
    }
  }

  private void add(String name, byte[] content) {
    try {
      if (content.length > MAX_LEVEL_BYTES) {
        throw new IOException("too long for a level");
      }
      found.add(new Found(Levels.numberOf(name), Levels.read(content)));
    } catch (IOException e) {
      Gdx.app.error("LevelExchange", "reading " + name, e);
      unusable++;
    }
  }

  /** Saves what was found: first the levels that can keep their number, then the others where there is room. */
  private Result save() {
    Set<Level> present = new HashSet<>();
    for (Levels.Entry level : Levels.all()) {
      present.add(level.level());
    }
    found.sort(Comparator.comparingInt(Found::number));

    List<Found> others = new ArrayList<>();
    for (Found each : found) {
      if (!present.add(each.level)) {
        known++;
      } else if (each.number > 0 && !Levels.isTaken(each.number)) {
        saveAs(each.number, each.level);
      } else {
        others.add(each);
      }
    }
    for (Found each : others) {
      saveAs(Levels.nextFree(), each.level);
    }
    Collections.sort(added);
    return new Result(added, known, unusable, unsaved);
  }

  /** @param number 0 if there is none left */
  private void saveAs(int number, Level level) {
    if (number == 0) {
      unsaved++;
      return;
    }
    try {
      Levels.save(number, level);
      added.add(number);
    } catch (IOException e) {
      Gdx.app.error("LevelExchange", "saving level " + number, e);
      unsaved++;
    }
  }
}
