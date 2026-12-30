package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Asks for a line of text or a number, with notes above it. */
final class TextDialog extends EditorDialog {

  private static final int MAX_NOTES = 12;

  private final List<String> notes;
  private final String prompt;
  private final int maxLength;
  private final boolean number;
  private final PcSpeaker speaker;
  private final StringBuilder input;
  private final Consumer<String> onEnter;
  // A number offered is replaced by the first digit typed, not added to.
  private boolean offered;

  private TextDialog(Painter painter, List<String> notes, String prompt, String text, int maxLength, boolean number,
                     PcSpeaker speaker, Consumer<String> onEnter) {
    // With room for the widest letter.
    super(painter, widthFor(painter, withLine(notes, prompt + " " + "W".repeat(maxLength) + "_"), 140),
      3 * MARGIN + (notes.isEmpty() ? 1 : notes.size() + 2) * LINE_HEIGHT + EditorButton.HEIGHT);
    this.notes = notes;
    this.prompt = prompt;
    this.maxLength = maxLength;
    this.number = number;
    this.speaker = speaker;
    this.input = new StringBuilder(text.substring(0, Math.min(text.length(), maxLength)));
    this.onEnter = onEnter;
    offered = number;
    addButton("Enter", "OK", this::enter);
    addButton("Esc", "Cancel", this::close);
  }

  static TextDialog text(Painter painter, String prompt, String text, int maxLength, PcSpeaker speaker,
                         Consumer<String> onEnter) {
    return new TextDialog(painter, List.of(), prompt, text, maxLength, false, speaker, onEnter);
  }

  static TextDialog number(Painter painter, List<String> notes, String prompt, int offered, PcSpeaker speaker,
                           Consumer<Integer> onEnter) {
    List<String> shown = notes;
    if (notes.size() > MAX_NOTES) {
      shown = withLine(notes.subList(0, MAX_NOTES), "... and " + (notes.size() - MAX_NOTES) + " more.");
    }
    return new TextDialog(painter, shown, prompt, String.valueOf(offered), String.valueOf(Levels.MAX_NUMBER).length(), true,
      speaker, input -> onEnter.accept(Integer.parseInt(input)));
  }

  private static List<String> withLine(List<String> lines, String line) {
    List<String> longer = new ArrayList<>(lines);
    longer.add(line);
    return longer;
  }

  private void enter() {
    if (number && (input.isEmpty() || Integer.parseInt(input.toString()) == 0)) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return;
    }
    close(() -> onEnter.accept(input.toString()));
  }

  @Override
  void keyDown(int keycode) {
    switch (keycode) {
      case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> enter();
      case Input.Keys.ESCAPE -> close();
      default -> {
      }
    }
  }

  @Override
  void keyTyped(char character) {
    if (character == '\b') {
      offered = false;
      if (!input.isEmpty()) {
        input.setLength(input.length() - 1);
      }
      return;
    }
    // Only what the files of the original can have.
    if (character < ' ' || character >= 127) {
      return;
    }
    if (number && !(character >= '0' && character <= '9')) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return;
    }
    if (offered) {
      offered = false;
      input.setLength(0);
    }
    if (input.length() < maxLength) {
      input.append(character);
    } else {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
    }
  }

  @Override
  void draw(Batch batch) {
    super.draw(batch);
    int line = 0;
    for (String note : notes) {
      drawLine(batch, line++, note, Ega.slot(5));
    }
    if (line > 0) {
      line++;
    }
    drawLine(batch, line, prompt + " " + input + "_", Ega.slot(15));
  }
}
