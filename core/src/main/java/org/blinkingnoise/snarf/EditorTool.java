package org.blinkingnoise.snarf;

/** What the level editor puts on the field, in the order of its toolbar. */
enum EditorTool {
  WALL(null, "wall", "W"),
  ERASER(null, "eraser", "space"),
  // In the order of MovingDirection.
  NEST_RIGHT(Item.NEST_RIGHT, "Snarf nest opening right", "P, right"),
  NEST_UP(Item.NEST_UP, "Snarf nest opening up", "P, up"),
  NEST_LEFT(Item.NEST_LEFT, "Snarf nest opening left", "P, left"),
  NEST_DOWN(Item.NEST_DOWN, "Snarf nest opening down", "P, down"),
  KEY(Item.KEY, "key", "K"),
  LOCK(Item.LOCK, "locked door", "L"),
  // By the side the hero comes from: he goes down into the opening above.
  TELEPORT_DOWN(Item.TELEPORT_DOWN, "teleport entered from above", "T, up"),
  TELEPORT_UP(Item.TELEPORT_UP, "teleport entered from below", "T, down"),
  TELEPORT_RIGHT(Item.TELEPORT_RIGHT, "teleport entered from the left", "T, left"),
  TELEPORT_LEFT(Item.TELEPORT_LEFT, "teleport entered from the right", "T, right"),
  CROWN(Item.CROWN, "crown, 100 points", "C"),
  RING_10(Item.RING_10, "ring, 10 points", "1"),
  RING_5(Item.RING_5, "ring, 5 points", "2"),
  RING_1(Item.RING_1, "ring, 1 point", "3"),
  FIRST_AID(Item.FIRST_AID, "First Aid station", "F"),
  HERO(Item.HERO, "the hero", "H");

  /** What it puts there, null for the wall and the eraser. */
  final Item item;
  final String label;
  /** The keys that put it at the cursor. */
  final String keys;

  EditorTool(Item item, String label, String keys) {
    this.item = item;
    this.label = label;
    this.keys = keys;
  }

  static EditorTool nest(MovingDirection exit) {
    return values()[NEST_RIGHT.ordinal() + exit.ordinal()];
  }

  /** @param side where the teleport is open */
  static EditorTool teleport(MovingDirection side) {
    return switch (side) {
      case UP -> TELEPORT_DOWN;
      case DOWN -> TELEPORT_UP;
      case LEFT -> TELEPORT_RIGHT;
      case RIGHT -> TELEPORT_LEFT;
    };
  }

  /** The tool that puts an item. */
  static EditorTool of(Item item) {
    return valueOf(item.name());
  }

  boolean isTeleport() {
    return item != null && item.isTeleport();
  }

  boolean isNest() {
    return item != null && item.isNest();
  }

  /** Whether it is drawn with while the mouse button is held; of the others one is put per click. */
  boolean isDrawnWith() {
    return this == WALL || this == ERASER || item.points > 0;
  }
}
