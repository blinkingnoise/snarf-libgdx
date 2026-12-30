package org.blinkingnoise.snarf;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A level while it is edited: what can be done to it, with undo and redo.
 * {@link EditorScreen} shows it.
 * <p>
 * Changes are made to the level directly, and {@link #finishStep} makes
 * what changed since the last time one step to undo. A step is kept as a copy
 * of the whole level before it, which is small.
 */
final class LevelEditor {

  /** Column 40 is the hidden passage behind the right wall, nothing can be put there. */
  static final int COLUMNS = 39;
  static final int ROWS = Level.ROWS;

  // The limits of 2.60's editor (snarf.exe 0:6975-0:6b03).
  private static final int MAX_NESTS = 100;
  private static final int MAX_TREASURE_POINTS = 9803;

  private Level level;
  // 0 for a new level.
  private int number;
  // The level as it was at the end of the last step, and as it is in its
  // file - null if that is gone.
  private Level current;
  private Level saved;
  private final Deque<Level> undoSteps = new ArrayDeque<>();
  private final Deque<Level> redoSteps = new ArrayDeque<>();

  LevelEditor(Level level, int number) {
    open(level, number);
  }

  /** Goes on with another level. */
  void open(Level newLevel, int newNumber) {
    level = newLevel;
    number = newNumber;
    current = newLevel.copy();
    saved = current;
    undoSteps.clear();
    redoSteps.clear();
  }

  /** The level; another object after {@link #undo}, {@link #redo} and {@link #cancelStep}. */
  Level getLevel() {
    return level;
  }

  /** The number of the level, 0 for a new one. */
  int getNumber() {
    return number;
  }

  static boolean isOnField(int column, int row) {
    return column >= 1 && column <= COLUMNS && row >= 1 && row <= ROWS;
  }

  /**
   * Puts something on a cell in place of what is there. The hero is never
   * replaced, only moved.
   *
   * @return null, or why it can't be done
   */
  String place(EditorTool tool, int column, int row) {
    Level.Thing there = level.thingAt(column, row);
    if (there != null && there.item() == tool.item) {
      return null;
    }
    if (there != null && there.item() == Item.HERO) {
      return "The hero is here, put him somewhere else first.";
    }
    boolean replacesNest = there != null && there.item().isNest();
    if (tool.isNest() && level.countNests() - (replacesNest ? 1 : 0) >= MAX_NESTS) {
      return "There can't be more than " + MAX_NESTS + " nests.";
    }
    int points = tool.item == null ? 0 : tool.item.points;
    int replacedPoints = there == null ? 0 : there.item().points;
    if (points > 0 && level.treasurePoints() - replacedPoints + points > MAX_TREASURE_POINTS) {
      return "There can't be more treasure than " + MAX_TREASURE_POINTS + " points.";
    }

    if (tool == EditorTool.WALL) {
      level.setWall(column, row, true);
    } else if (tool == EditorTool.ERASER) {
      level.remove(column, row);
    } else {
      // A teleport leads nowhere until its destination is set.
      level.put(new Level.Thing(tool.item, column, row));
    }
    return null;
  }

  // --- Undo ---

  /** Makes everything changed since the last step a step of its own. */
  void finishStep() {
    if (!level.equals(current)) {
      undoSteps.push(current);
      redoSteps.clear();
      current = level.copy();
    }
  }

  /** Takes back everything changed since the last step. */
  void cancelStep() {
    level = current.copy();
  }

  /** @return whether there was a step to undo */
  boolean undo() {
    finishStep();
    return go(undoSteps, redoSteps);
  }

  /** @return whether there was a step to redo */
  boolean redo() {
    finishStep();
    return go(redoSteps, undoSteps);
  }

  private boolean go(Deque<Level> from, Deque<Level> to) {
    if (from.isEmpty()) {
      return false;
    }
    to.push(current);
    current = from.pop();
    level = current.copy();
    return true;
  }

  // --- Saving ---

  /** Whether the level is other than in its file. */
  boolean isChanged() {
    return !level.equals(saved);
  }

  /** Whether the level has a file of its own, other than a shipped one or a new one. */
  private boolean isOwn() {
    return number > 0 && Levels.hasFile(number);
  }

  /** The number to save under: the level's own, or the next one not in use. */
  int suggestedNumber() {
    if (isOwn()) {
      return number;
    }
    int free = Levels.nextFree();
    return free > 0 ? free : Levels.MAX_NUMBER;
  }

  /** Whether saving under a number would take the place of another level than this one. */
  boolean replacesOther(int newNumber) {
    return Levels.isTaken(newNumber) && !(newNumber == number && isOwn());
  }

  void save(int newNumber) throws IOException {
    finishStep();
    Levels.save(newNumber, current);
    number = newNumber;
    saved = current;
  }

  /**
   * The file of a level was deleted. If it is this one, it is a new level
   * from now on that isn't saved: its number may go to another one.
   */
  void fileDeleted(int deletedNumber) {
    if (deletedNumber == number) {
      number = 0;
      saved = null;
    }
  }
}
