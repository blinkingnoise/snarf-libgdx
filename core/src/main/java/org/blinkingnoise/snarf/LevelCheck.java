package org.blinkingnoise.snarf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Looks for what is wrong with a level before it is saved: what the hero
 * can't get to, teleports without a proper destination and nests that open
 * into a wall.
 * <p>
 * Which doors are best opened with which keys is not worked out. A door
 * counts as passable if there are enough keys on this side of it, so
 * nothing is reported that can be reached after all, but a level may still
 * be impossible without a report.
 */
final class LevelCheck {

  private record Cell(int x, int y) {
  }

  private final Level level;
  private final Maze maze;
  // The cells the hero gets to.
  private final Set<Cell> reached = new HashSet<>();
  // Those still to go on from, and the doors to open next.
  private final Deque<Cell> open = new ArrayDeque<>();
  private final List<Cell> doors = new ArrayList<>();
  private int keys;
  private boolean exitReached;

  private LevelCheck(Level level, Maze maze) {
    this.level = level;
    this.maze = maze;
  }

  /**
   * @param maze the maze made of the level
   * @return what is wrong, nothing if it is fine
   */
  static List<String> check(Level level, Maze maze) {
    LevelCheck check = new LevelCheck(level, maze);
    check.explore();
    return check.problems();
  }

  /**
   * Goes everywhere the hero can go. To get past a number of doors he needs
   * as many keys from before the last of them, so the doors come in rounds:
   * first everything without a door, then what is behind one, and so on.
   */
  private void explore() {
    enter(new Cell(maze.getStartX(), maze.getStartY()));
    for (int doorsOpened = 0; ; doorsOpened++) {
      while (!open.isEmpty()) {
        goOnFrom(open.pop());
      }
      if (doors.isEmpty() || keys <= doorsOpened) {
        return;
      }
      List<Cell> next = List.copyOf(doors);
      doors.clear();
      next.forEach(this::enter);
    }
  }

  private void enter(Cell cell) {
    if (!reached.add(cell)) {
      return;
    }
    open.push(cell);
    Level.Thing thing = maze.thingAt(cell.x, cell.y);
    if (thing != null && thing.item() == Item.KEY) {
      keys++;
    }
  }

  /** Comes to a cell; a teleport takes him on at once, but if it puts him onto another one, he stays there. */
  private void arrive(Cell cell) {
    Level.Thing thing = maze.thingAt(cell.x, cell.y);
    enter(thing == null || !thing.item().isTeleport() ? cell
      : new Cell(thing.destinationColumn(), Level.tileY(thing.destinationRow())));
  }

  private void goOnFrom(Cell cell) {
    for (MovingDirection direction : MovingDirection.values()) {
      Cell next = new Cell(cell.x + direction.dx, cell.y + direction.dy);
      if (maze.isExit(cell.x, cell.y, direction)) {
        exitReached = true;
      } else if (maze.canManEnter(next.x, next.y, direction, true)) {
        Level.Thing thing = maze.thingAt(next.x, next.y);
        if (thing != null && thing.item() == Item.LOCK) {
          doors.add(next);
        } else {
          arrive(next);
        }
      }
    }
  }

  private List<String> problems() {
    List<String> problems = new ArrayList<>();
    if (!exitReached) {
      problems.add("The hero can't get out: open the outer wall, but not on the left.");
    }
    addUnreached(problems, "treasure", "treasures", Item.CROWN, Item.RING_10, Item.RING_5, Item.RING_1);
    addUnreached(problems, "key", "keys", Item.KEY);
    addUnreached(problems, "First Aid station", "First Aid stations", Item.FIRST_AID);
    for (Level.Thing thing : level.things()) {
      if (thing.item().isTeleport()) {
        addTeleport(problems, thing);
      } else if (thing.item().isNest()) {
        MovingDirection exit = thing.item().direction;
        if (!maze.isFree(thing.column() + exit.dx, Level.tileY(thing.row()) + exit.dy)) {
          problems.add("The nest" + at(thing) + " doesn't open onto a free cell.");
        }
      }
    }
    return problems;
  }

  private void addUnreached(List<String> problems, String one, String several, Item... items) {
    int count = 0;
    for (Level.Thing thing : level.things()) {
      for (Item item : items) {
        if (thing.item() == item && !reached.contains(new Cell(thing.column(), Level.tileY(thing.row())))) {
          count++;
        }
      }
    }
    if (count > 0) {
      problems.add("The hero can't get to " + count + " " + (count == 1 ? one : several) + ".");
    }
  }

  private void addTeleport(List<String> problems, Level.Thing teleport) {
    int column = teleport.destinationColumn();
    int row = teleport.destinationRow();
    int x = column;
    int y = Level.tileY(row);
    if (maze.isBorder(x, y)) {
      problems.add("The teleport" + at(teleport) + " leads out of the field.");
    } else if (column == teleport.column() && row == teleport.row()) {
      problems.add("The teleport" + at(teleport) + " leads nowhere.");
    } else if (maze.isWall(x, y)) {
      problems.add("The teleport" + at(teleport) + " leads into a wall.");
    }
  }

  private static String at(Level.Thing thing) {
    return " at column " + thing.column() + ", row " + thing.row();
  }
}
