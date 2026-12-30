package org.blinkingnoise.snarf;

/** The cells between two positions of the mouse, which may be far apart when it is moved fast. */
final class Line {

  interface CellVisitor {
    void visit(int x, int y);
  }

  private Line() {
  }

  /** Visits the cells on a line, one per column or row, whichever are more, with both ends. */
  static void forEachCell(int fromX, int fromY, int toX, int toY, CellVisitor visitor) {
    int steps = Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY));
    for (int i = 0; i <= steps; i++) {
      float part = steps == 0 ? 0 : i / (float) steps;
      visitor.visit(Math.round(fromX + (toX - fromX) * part), Math.round(fromY + (toY - fromY) * part));
    }
  }
}
