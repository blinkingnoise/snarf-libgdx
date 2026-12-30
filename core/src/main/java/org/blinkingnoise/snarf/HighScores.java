package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The high score list, best first. It is kept in ~/.snarf/highscores.json. */
final class HighScores {

  static final int SIZE = 64;
  static final int MAX_NAME_LENGTH = 11;

  private static final String FILE = ".snarf/highscores.json";

  /** A line of the list, with the names it has in the file. */
  static final class Entry {
    String name = "";
    long score;
  }

  private final List<Entry> entries = new ArrayList<>();

  private HighScores() {
  }

  /** The list saved; an empty one if there is none or it can't be read. */
  static HighScores load() {
    HighScores highScores = new HighScores();
    FileHandle file = Snarf.playerFile(FILE);
    if (!file.exists()) {
      return highScores;
    }
    try {
      for (Entry saved : json().fromJson(Entry[].class, file)) {
        Entry entry = highScores.insert(saved.score);
        if (entry != null && saved.name != null) {
          entry.name = saved.name;
        }
      }
    } catch (RuntimeException e) {
      Gdx.app.error("HighScores", "loading " + FILE, e);
    }
    return highScores;
  }

  void save() {
    try {
      Snarf.playerFile(FILE).writeString(json().prettyPrint(entries.toArray(new Entry[0])), false, "UTF-8");
    } catch (RuntimeException e) {
      Gdx.app.error("HighScores", "saving " + FILE, e);
    }
  }

  private static Json json() {
    return new Json(JsonWriter.OutputType.json);
  }

  List<Entry> entries() {
    return Collections.unmodifiableList(entries);
  }

  /** The best score, 0 if there is none. */
  long best() {
    return entries.isEmpty() ? 0 : entries.get(0).score;
  }

  /**
   * Puts a score in its place, after those that are as good.
   *
   * @return its entry, still without a name, or null if the score doesn't make the list
   */
  Entry insert(long score) {
    int index = 0;
    while (index < entries.size() && entries.get(index).score >= score) {
      index++;
    }
    if (score <= 0 || index == SIZE) {
      return null;
    }
    Entry entry = new Entry();
    entry.score = score;
    entries.add(index, entry);
    if (entries.size() > SIZE) {
      entries.remove(SIZE);
    }
    return entry;
  }
}
