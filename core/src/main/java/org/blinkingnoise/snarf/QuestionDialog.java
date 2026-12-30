package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.List;

/** Asks yes or no. */
final class QuestionDialog extends EditorDialog {

  private final String question;
  private final Runnable onYes;
  private final Runnable onNo;

  QuestionDialog(Painter painter, String question, Runnable onYes, Runnable onNo) {
    super(painter, widthFor(painter, List.of(question), 100), 3 * MARGIN + LINE_HEIGHT + EditorButton.HEIGHT);
    this.question = question;
    this.onYes = onYes;
    this.onNo = onNo;
    addButton("Y", "Yes", () -> close(onYes));
    addButton("N", "No", () -> close(onNo));
  }

  @Override
  void keyDown(int keycode) {
    if (keycode == Input.Keys.ESCAPE) {
      close(onNo);
    }
  }

  // By the character: Y is in a different place on a German keyboard.
  @Override
  void keyTyped(char character) {
    switch (character) {
      case 'y', 'Y' -> close(onYes);
      case 'n', 'N' -> close(onNo);
      default -> {
      }
    }
  }

  @Override
  void draw(Batch batch) {
    super.draw(batch);
    drawLine(batch, 0, question, Ega.slot(15));
  }
}
