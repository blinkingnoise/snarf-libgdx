package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.List;

/**
 * A box over the field of the level editor that takes all keys and clicks
 * until it is closed. Coordinates are pixels of the playfield, y up.
 */
abstract class EditorDialog implements Disposable {

  static final int MARGIN = 12;
  static final int LINE_HEIGHT = 10;
  // The middle of the field with its frame.
  private static final int CENTRE_X = 41 * Snarf.TILE_SIZE / 2;
  private static final int CENTRE_Y = 10 * Snarf.TILE_SIZE;

  final Painter painter;
  final float left;
  final float bottom;
  final float width;
  final float height;
  private final List<EditorButton> buttons = new ArrayList<>();
  private Runnable afterwards;

  EditorDialog(Painter painter, float width, float height) {
    this.painter = painter;
    this.width = width;
    this.height = height;
    left = CENTRE_X - (int) width / 2;
    bottom = CENTRE_Y - (int) height / 2;
  }

  /** The width a dialog needs for its lines, but no less than for its buttons. */
  static float widthFor(Painter painter, List<String> lines, float minWidth) {
    float width = minWidth;
    for (String line : lines) {
      width = Math.max(width, painter.width(line));
    }
    return width + 2 * MARGIN;
  }

  /** Adds a button in the bottom line, to the right of those there are. */
  final void addButton(String key, String label, Runnable action) {
    float x = left + MARGIN;
    if (!buttons.isEmpty()) {
      EditorButton last = buttons.get(buttons.size() - 1);
      x = last.x() + last.width() + 6;
    }
    buttons.add(new EditorButton(painter, key, label, x, bottom + 8, action));
  }

  /** @param next what happens once the dialog is gone; it may open another one */
  final void close(Runnable next) {
    afterwards = next;
  }

  final void close() {
    close(() -> {
    });
  }

  /** What to do now that the dialog is closed, null while it is open. */
  final Runnable afterwards() {
    return afterwards;
  }

  abstract void keyDown(int keycode);

  void keyTyped(char character) {
  }

  final void touchDown(float x, float y, boolean rightButton) {
    for (EditorButton button : buttons) {
      if (button.contains(x, y)) {
        button.action().run();
        return;
      }
    }
    touched(x, y, rightButton);
  }

  /** A click beside the buttons. */
  void touched(float x, float y, boolean rightButton) {
  }

  void dragged(float x, float y) {
  }

  void scrolled(int rows) {
  }

  void draw(Batch batch) {
    painter.fill(batch, left, bottom, width, height, Color.WHITE);
    painter.fill(batch, left + 1, bottom + 1, width - 2, height - 2, Color.BLACK);
    for (EditorButton button : buttons) {
      button.draw(batch);
    }
  }

  /** Draws a line of text, counted from the top. */
  final void drawLine(Batch batch, int line, String string, Color color) {
    painter.text(batch, string, left + MARGIN, bottom + height - MARGIN - Painter.TEXT_HEIGHT - line * LINE_HEIGHT, color);
  }

  @Override
  public void dispose() {
  }
}
