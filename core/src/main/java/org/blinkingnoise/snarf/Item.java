package org.blinkingnoise.snarf;

/** What can be on a cell of a level, walls aside. */
enum Item {
  /** The man, where he starts; no tile of a level. */
  HERO(0, null, 0),
  // By the direction out of them.
  NEST_RIGHT(2, MovingDirection.RIGHT, 0),
  NEST_UP(1, MovingDirection.UP, 0),
  NEST_LEFT(4, MovingDirection.LEFT, 0),
  NEST_DOWN(3, MovingDirection.DOWN, 0),
  // By the direction the man enters them in.
  TELEPORT_RIGHT(8, MovingDirection.RIGHT, 0),
  TELEPORT_UP(9, MovingDirection.UP, 0),
  TELEPORT_LEFT(10, MovingDirection.LEFT, 0),
  TELEPORT_DOWN(7, MovingDirection.DOWN, 0),
  CROWN(16, null, 100),
  RING_10(14, null, 10),
  RING_5(15, null, 5),
  RING_1(13, null, 1),
  KEY(11, null, 0),
  LOCK(5, null, 0),
  FIRST_AID(23, null, 0);

  /** Its tile in assets/map.png, from 1 on, row by row. */
  final int tile;
  /** The direction out of a nest or into a teleport, otherwise null. */
  final MovingDirection direction;
  /** What treasure is worth, otherwise 0. */
  final int points;

  Item(int tile, MovingDirection direction, int points) {
    this.tile = tile;
    this.direction = direction;
    this.points = points;
  }

  /** The item a tile shows, null if it is none of them. */
  static Item ofTile(int tile) {
    for (Item item : values()) {
      if (item.tile == tile && item != HERO) {
        return item;
      }
    }
    return null;
  }

  static Item nest(MovingDirection exit) {
    return values()[NEST_RIGHT.ordinal() + exit.ordinal()];
  }

  static Item teleport(MovingDirection entry) {
    return values()[TELEPORT_RIGHT.ordinal() + entry.ordinal()];
  }

  boolean isNest() {
    return direction != null && this == nest(direction);
  }

  boolean isTeleport() {
    return direction != null && this == teleport(direction);
  }
}
