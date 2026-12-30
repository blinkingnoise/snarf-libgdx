package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.List;

/** Keeps the editor waiting for a window of the system. */
final class WaitDialog extends EditorDialog {

  private static final String TEXT = "Choose a file in the window that has opened.";

  private final Runnable onStop;

  /** @param onStop what happens if the player doesn't want to wait any more */
  WaitDialog(Painter painter, Runnable onStop) {
    super(painter, widthFor(painter, List.of(TEXT), 0), 3 * MARGIN + LINE_HEIGHT + EditorButton.HEIGHT);
    this.onStop = onStop;
    addButton("Esc", "Never mind", () -> close(onStop));
  }

  @Override
  void keyDown(int keycode) {
    if (keycode == Input.Keys.ESCAPE) {
      close(onStop);
    }
  }

  @Override
  void draw(Batch batch) {
    super.draw(batch);
    drawLine(batch, 0, TEXT, Ega.slot(15));
  }
}
