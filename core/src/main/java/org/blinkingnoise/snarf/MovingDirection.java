package org.blinkingnoise.snarf;

public enum MovingDirection {
  RIGHT(1, 0),
  UP(0, 1),
  LEFT(-1, 0),
  DOWN(0, -1);

  public final int dx;
  public final int dy;

  MovingDirection(int dx, int dy) {
    this.dx = dx;
    this.dy = dy;
  }

  public MovingDirection opposite() {
    return switch (this) {
      case RIGHT -> LEFT;
      case LEFT -> RIGHT;
      case UP -> DOWN;
      case DOWN -> UP;
    };
  }

  // Enum order RIGHT,UP,LEFT,DOWN mirrors the original's numeric dir codes
  // (0-3) exactly, so (dir+1)&3 / (dir-1)&3 from move_bug()'s shot-evasion
  // logic (MOVE.C:308) become plain ordinal rotation.
  public MovingDirection turnLeft() {
    return values()[(ordinal() + 1) % 4];
  }

  public MovingDirection turnRight() {
    return values()[(ordinal() + 3) % 4];
  }
}
