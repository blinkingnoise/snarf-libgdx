package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.List;

/** The list of all levels, to open or delete one, start a new one, and pass levels on. */
final class LevelListDialog extends EditorDialog {

  /** What can be done from the list; it is closed before. */
  interface Actions {

    /** @param level the one chosen, null for a new one */
    void open(Levels.Entry level);

    /** @param level one that has a file */
    void delete(Levels.Entry level);

    void export(Levels.Entry level);

    /** Exports all levels of the player, there is at least one. */
    void exportAll();

    void importLevels();
  }

  private static final int ROWS = 20;
  // The columns of an entry: where the number ends and the others start, from the left of the list.
  private static final int NUMBER_END = 18;
  private static final int ORIGIN_X = 30;
  private static final int NAME_X = 144;
  private static final int AUTHOR_X = 326;
  private static final int LIST_WIDTH = 504;
  private static final int COLUMN_GAP = 6;
  // The first entry; the levels follow.
  private static final String NEW_LEVEL = "new empty level";

  private final List<Levels.Entry> levels;
  private final Actions actions;
  private final PcSpeaker speaker;
  private int selected = 0;
  // The first entry shown.
  private int top = 0;

  /** @param number the level to select */
  LevelListDialog(Painter painter, List<Levels.Entry> levels, int number, PcSpeaker speaker, Actions actions) {
    super(painter, LIST_WIDTH + 2 * MARGIN, 3 * MARGIN + ROWS * LINE_HEIGHT + EditorButton.HEIGHT);
    this.levels = levels;
    this.speaker = speaker;
    this.actions = actions;
    for (int i = 0; i < levels.size(); i++) {
      if (levels.get(i).number() == number) {
        select(i + 1);
      }
    }
    addButton("Enter", "Open", this::openSelected);
    addButton("Del", "Delete", this::deleteSelected);
    addButton("E", "Export", this::exportSelected);
    addButton("A", "Export all", this::exportAll);
    addButton("I", "Import", () -> close(actions::importLevels));
    addButton("Esc", "Close", this::close);
  }

  private void select(int entry) {
    selected = Math.min(Math.max(entry, 0), levels.size());
    top = Math.min(Math.max(top, selected - ROWS + 1), selected);
  }

  private void openSelected() {
    Levels.Entry level = selected == 0 ? null : levels.get(selected - 1);
    close(() -> actions.open(level));
  }

  /** Only the files of the player can be deleted, not what is shipped. */
  private void deleteSelected() {
    if (selected == 0 || !levels.get(selected - 1).own()) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return;
    }
    Levels.Entry level = levels.get(selected - 1);
    close(() -> actions.delete(level));
  }

  private void exportSelected() {
    if (selected == 0) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return;
    }
    Levels.Entry level = levels.get(selected - 1);
    close(() -> actions.export(level));
  }

  private void exportAll() {
    if (levels.stream().noneMatch(Levels.Entry::own)) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return;
    }
    close(actions::exportAll);
  }

  @Override
  void keyDown(int keycode) {
    switch (keycode) {
      case Input.Keys.UP -> select(selected - 1);
      case Input.Keys.DOWN -> select(selected + 1);
      case Input.Keys.PAGE_UP -> select(selected - ROWS);
      case Input.Keys.PAGE_DOWN -> select(selected + ROWS);
      case Input.Keys.HOME -> select(0);
      case Input.Keys.END -> select(levels.size());
      case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> openSelected();
      case Input.Keys.FORWARD_DEL, Input.Keys.BACKSPACE -> deleteSelected();
      case Input.Keys.ESCAPE, Input.Keys.F4 -> close();
      default -> {
      }
    }
  }

  @Override
  void keyTyped(char character) {
    switch (character) {
      case 'e', 'E' -> exportSelected();
      case 'a', 'A' -> exportAll();
      case 'i', 'I' -> close(actions::importLevels);
      default -> {
      }
    }
  }

  private float rowY(int row) {
    return bottom + height - MARGIN - (row + 1) * LINE_HEIGHT;
  }

  /** A click selects a level, one more opens it. */
  @Override
  void touched(float x, float y, boolean rightButton) {
    int row = (int) Math.floor((bottom + height - MARGIN - y) / LINE_HEIGHT);
    int entry = top + row;
    if (x < left || x >= left + width || row < 0 || row >= ROWS || entry > levels.size()) {
      return;
    }
    if (entry == selected) {
      openSelected();
    } else {
      select(entry);
    }
  }

  @Override
  void scrolled(int rows) {
    select(selected + rows);
  }

  @Override
  void draw(Batch batch) {
    super.draw(batch);
    for (int row = 0; row < ROWS && top + row <= levels.size(); row++) {
      int entry = top + row;
      boolean isSelected = entry == selected;
      if (isSelected) {
        painter.fill(batch, left + MARGIN / 2f, rowY(row), width - MARGIN, LINE_HEIGHT, Ega.slot(9));
      }
      float y = rowY(row) + 1;
      if (entry == 0) {
        painter.text(batch, NEW_LEVEL, left + MARGIN, y, Ega.slot(isSelected ? 15 : 14));
      } else {
        Levels.Entry level = levels.get(entry - 1);
        drawLevel(batch, level, y, Ega.slot(isSelected ? 15 : level.own() ? 5 : 14));
      }
    }
  }

  private void drawLevel(Batch batch, Levels.Entry level, float y, Color color) {
    float x = left + MARGIN;
    String origin = !level.own() ? "comes with the game" : Levels.isShipped(level.number()) ? "replaced by yours" : "yours";
    painter.textUpTo(batch, String.valueOf(level.number()), x + NUMBER_END, y, color);
    painter.text(batch, origin, x + ORIGIN_X, y, color);
    painter.text(batch, painter.shorten(level.name(), AUTHOR_X - NAME_X - COLUMN_GAP), x + NAME_X, y, color);
    painter.text(batch, painter.shorten(level.author(), LIST_WIDTH - AUTHOR_X), x + AUTHOR_X, y, color);
  }
}
