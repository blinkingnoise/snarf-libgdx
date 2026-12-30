package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * The level editor: the field with a toolbar in place of the status line
 * and what goes on in the bottom bar.
 * <p>
 * The mouse draws with the tool chosen in the toolbar, its right button
 * erases. The cursor goes where the mouse is and can be moved with the
 * cursor keys; the letters, those of 2.60's editor, put things there. What
 * is done to the level is up to {@link LevelEditor}.
 */
public final class EditorScreen extends ScreenAdapter implements FileTarget {

  /** What the next key or click is for, if not the usual. */
  private enum Question { NONE, NEST_EXIT, TELEPORT_SIDE, TELEPORT_DESTINATION }

  private static final float MESSAGE_SECONDS = 5;
  // How a cursor key held repeats: the backend only does that for characters.
  private static final float REPEAT_DELAY_SECONDS = 0.35f;
  private static final float REPEAT_SECONDS = 0.05f;

  // The toolbar, in the pixels of the status line it replaces (see StatusLine).
  private static final int BAR_Y = 20 * TILE_SIZE;
  private static final int BAR_HEIGHT = 2 * TILE_SIZE;
  private static final int BAR_WIDTH = 41 * TILE_SIZE;
  private static final int TOOLS_X = 8;
  private static final int TOOLS_Y = BAR_Y + 8;
  private static final int TOOL_STEP = 20;
  private static final int BUTTONS_X = 380;
  private static final int BUTTON_GAP = 4;
  // Standing and facing right, as he starts (see Player#draw).
  private static final int HERO_FRAME = 4;
  private static final float BOTTOM_TEXT_Y = StatusLine.BOTTOM_BAR_Y_PX + 4;

  private final Snarf game;
  private final Player hero = new Player();
  private final LevelEditor editor;
  private final List<EditorButton> buttons = new ArrayList<>();
  private Maze maze;
  // Whether the maze is no longer what the level is.
  private boolean mazeOutdated = true;

  private EditorTool tool = EditorTool.WALL;
  private int column = 21;
  private int row = 10;
  private Question question = Question.NONE;
  // The teleport whose destination is asked for.
  private int teleportColumn;
  private int teleportRow;
  // What the mouse button held draws with, null if none is.
  private EditorTool drawingWith;
  private int drawingButton;

  private EditorDialog dialog;
  // The key that opened the dialog: what it types is not for the dialog.
  private int openingKey = Input.Keys.UNKNOWN;
  private String message = "";
  private float messageTime;
  // Where the mouse is, in pixels of the playfield, and whether that is on a cell.
  private float mouseX;
  private float mouseY;
  private boolean onField;
  private int heldKey = Input.Keys.UNKNOWN;
  private float repeatTime;

  private final Vector2 point = new Vector2();

  private final InputAdapter input = new InputAdapter() {
    @Override
    public boolean keyDown(int keycode) {
      if (GameScreen.MODIFIER_KEYS.contains(keycode)) {
        return true;
      }
      openingKey = Input.Keys.UNKNOWN;
      boolean cursorKey = isCursorKey(keycode) && question != Question.NEST_EXIT && question != Question.TELEPORT_SIDE;
      heldKey = cursorKey ? keycode : Input.Keys.UNKNOWN;
      repeatTime = REPEAT_DELAY_SECONDS;
      EditorDialog before = dialog;
      onKeyDown(keycode);
      if (dialog != before) {
        openingKey = keycode;
      }
      return true;
    }

    @Override
    public boolean keyUp(int keycode) {
      if (keycode == openingKey) {
        openingKey = Input.Keys.UNKNOWN;
      }
      return true;
    }

    @Override
    public boolean keyTyped(char character) {
      if (dialog != null && openingKey == Input.Keys.UNKNOWN) {
        dialog.keyTyped(character);
        goOnAfterDialog();
      }
      return true;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
      onField = moveMouse(screenX, screenY);
      onTouchDown(button);
      return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
      boolean wasOnField = onField;
      int fromColumn = column;
      int fromRow = row;
      onField = moveMouse(screenX, screenY);
      if (dialog != null) {
        dialog.dragged(mouseX, mouseY);
      } else if (drawingWith != null && onField) {
        // Back on the field, it goes on from there.
        Line.forEachCell(wasOnField ? fromColumn : column, wasOnField ? fromRow : row, column, row,
          (x, y) -> change(drawingWith, x, y));
      }
      return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
      if (button == drawingButton) {
        stopDrawing();
      }
      return true;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
      onField = moveMouse(screenX, screenY);
      return true;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
      if (dialog != null) {
        dialog.scrolled(Math.round(amountY));
      }
      return true;
    }
  };

  /** @param level the level to edit */
  public EditorScreen(Snarf game, Levels.Entry level) {
    this.game = game;
    editor = new LevelEditor(level.level(), level.number());
    float y = BAR_Y + 18;
    addButton(BUTTONS_X, y, "F1", "Save", this::save);
    addButtonBeside("F2", "Walls", this::editWalls);
    addButtonBeside("F4", "Levels", this::listLevels);
    addButtonBeside("F5", "Play", this::tryOut);
    y = BAR_Y + 3;
    addButton(BUTTONS_X, y, "U", "Undo", this::undo);
    addButtonBeside("R", "Redo", this::redo);
    addButtonBeside("N", "Title", this::askTitle);
    addButtonBeside("F8", "Clear", this::clear);
    addButtonBeside("Esc", "Quit", this::quit);
  }

  private void addButton(float x, float y, String key, String label, Runnable action) {
    buttons.add(new EditorButton(game.painter, key, label, x, y, () -> command(action)));
  }

  private void addButtonBeside(String key, String label, Runnable action) {
    EditorButton last = buttons.get(buttons.size() - 1);
    addButton(last.x() + last.width() + BUTTON_GAP, last.y(), key, label, action);
  }

  // --- Keys ---

  private static boolean isCursorKey(int keycode) {
    return cursorDirection(keycode) != null;
  }

  private static MovingDirection cursorDirection(int keycode) {
    return switch (keycode) {
      case Input.Keys.RIGHT -> MovingDirection.RIGHT;
      case Input.Keys.UP -> MovingDirection.UP;
      case Input.Keys.LEFT -> MovingDirection.LEFT;
      case Input.Keys.DOWN -> MovingDirection.DOWN;
      default -> null;
    };
  }

  private void onKeyDown(int keycode) {
    if (dialog != null) {
      dialog.keyDown(keycode);
      goOnAfterDialog();
      return;
    }
    MovingDirection direction = cursorDirection(keycode);
    switch (question) {
      case NEST_EXIT -> {
        question = Question.NONE;
        if (direction != null) {
          put(EditorTool.nest(direction));
        }
      }
      case TELEPORT_SIDE -> {
        question = Question.NONE;
        if (direction != null) {
          put(EditorTool.teleport(direction));
        }
      }
      case TELEPORT_DESTINATION -> {
        if (direction != null) {
          moveCursor(direction);
        } else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
          setDestination();
        } else if (keycode == Input.Keys.ESCAPE) {
          cancelQuestion();
        }
      }
      case NONE -> {
        if (direction != null) {
          moveCursor(direction);
        } else {
          usualKey(keycode);
        }
      }
    }
  }

  private void usualKey(int keycode) {
    switch (keycode) {
      case Input.Keys.W -> put(EditorTool.WALL);
      case Input.Keys.SPACE -> put(EditorTool.ERASER);
      case Input.Keys.P -> question = Question.NEST_EXIT;
      case Input.Keys.K -> put(EditorTool.KEY);
      case Input.Keys.L -> put(EditorTool.LOCK);
      case Input.Keys.T -> question = Question.TELEPORT_SIDE;
      case Input.Keys.C -> put(EditorTool.CROWN);
      case Input.Keys.NUM_1, Input.Keys.NUMPAD_1 -> put(EditorTool.RING_10);
      case Input.Keys.NUM_2, Input.Keys.NUMPAD_2 -> put(EditorTool.RING_5);
      case Input.Keys.NUM_3, Input.Keys.NUMPAD_3 -> put(EditorTool.RING_1);
      case Input.Keys.F -> put(EditorTool.FIRST_AID);
      case Input.Keys.H -> put(EditorTool.HERO);
      case Input.Keys.F1 -> command(this::save);
      case Input.Keys.F2, Input.Keys.F3 -> command(this::editWalls);
      case Input.Keys.F4 -> command(this::listLevels);
      case Input.Keys.F5 -> command(this::tryOut);
      case Input.Keys.F8 -> command(this::clear);
      case Input.Keys.U -> command(this::undo);
      case Input.Keys.R -> command(this::redo);
      case Input.Keys.N -> command(this::askTitle);
      case Input.Keys.ESCAPE -> command(this::quit);
      default -> {
      }
    }
  }

  /** The key of a cursor movement held down: again and again after a while. */
  private void repeatHeldKey(float delta) {
    if (heldKey == Input.Keys.UNKNOWN) {
      return;
    }
    if (!Gdx.input.isKeyPressed(heldKey)) {
      heldKey = Input.Keys.UNKNOWN;
      return;
    }
    repeatTime -= Math.min(delta, REPEAT_DELAY_SECONDS);
    while (repeatTime <= 0) {
      repeatTime += REPEAT_SECONDS;
      onKeyDown(heldKey);
    }
  }

  private void moveCursor(MovingDirection direction) {
    // Rows count down, tiles up.
    if (LevelEditor.isOnField(column + direction.dx, row - direction.dy)) {
      column += direction.dx;
      row -= direction.dy;
    }
  }

  // --- Mouse ---

  /** @return whether the mouse is on the field; the cursor is there then, unless a dialog is open */
  private boolean moveMouse(int screenX, int screenY) {
    game.viewport.unproject(point.set(screenX, screenY));
    mouseX = point.x * TILE_SIZE;
    mouseY = point.y * TILE_SIZE;
    int mouseColumn = (int) Math.floor(point.x);
    int mouseRow = Level.tileY((int) Math.floor(point.y));
    boolean onField = LevelEditor.isOnField(mouseColumn, mouseRow);
    if (onField && dialog == null) {
      column = mouseColumn;
      row = mouseRow;
    }
    return onField;
  }

  private void onTouchDown(int button) {
    boolean rightButton = button == Input.Buttons.RIGHT;
    if (dialog != null) {
      dialog.touchDown(mouseX, mouseY, rightButton);
      goOnAfterDialog();
      return;
    }
    if (drawingWith != null || (button != Input.Buttons.LEFT && !rightButton)) {
      return;
    }
    for (EditorButton each : buttons) {
      if (each.contains(mouseX, mouseY)) {
        each.action().run();
        return;
      }
    }
    EditorTool chosen = toolAtMouse();
    if (chosen != null) {
      cancelQuestion();
      tool = chosen;
    } else if (!onField) {
      return;
    } else if (question == Question.TELEPORT_DESTINATION) {
      if (rightButton) {
        cancelQuestion();
      } else {
        setDestination();
      }
    } else {
      cancelQuestion();
      EditorTool used = rightButton ? EditorTool.ERASER : tool;
      if (used.isDrawnWith()) {
        drawingWith = used;
        drawingButton = button;
        change(used, column, row);
      } else {
        put(used);
      }
    }
  }

  private void stopDrawing() {
    if (drawingWith != null) {
      drawingWith = null;
      editor.finishStep();
    }
  }

  private EditorTool toolAtMouse() {
    int index = (int) Math.floor((mouseX - TOOLS_X + 2) / TOOL_STEP);
    boolean inside = index >= 0 && index < EditorTool.values().length && mouseY >= BAR_Y && mouseY < BAR_Y + BAR_HEIGHT;
    return inside ? EditorTool.values()[index] : null;
  }

  // --- Changing the level ---

  /** Puts something at the cursor; a teleport then asks where it leads. */
  private void put(EditorTool used) {
    if (!change(used, column, row)) {
      return;
    }
    if (used.isTeleport()) {
      teleportColumn = column;
      teleportRow = row;
      question = Question.TELEPORT_DESTINATION;
    } else {
      editor.finishStep();
    }
  }

  /** @return whether it was possible; if not, the bottom bar says why */
  private boolean change(EditorTool used, int cellColumn, int cellRow) {
    String problem = editor.place(used, cellColumn, cellRow);
    if (problem != null) {
      refuse(problem);
      return false;
    }
    mazeOutdated = true;
    return true;
  }

  private void setDestination() {
    question = Question.NONE;
    Level level = editor.getLevel();
    level.put(level.thingAt(teleportColumn, teleportRow).leadingTo(column, row));
    editor.finishStep();
    mazeOutdated = true;
  }

  /** Forgets what was asked; a teleport without its destination goes, too. */
  private void cancelQuestion() {
    if (question == Question.TELEPORT_DESTINATION) {
      editor.cancelStep();
      mazeOutdated = true;
    }
    question = Question.NONE;
  }

  // --- Commands ---

  /** Runs what a button or its key stands for, after what was going on is finished. */
  private void command(Runnable action) {
    stopDrawing();
    cancelQuestion();
    action.run();
  }

  private void undo() {
    if (editor.undo()) {
      mazeOutdated = true;
    } else {
      refuse("There is nothing to undo.");
    }
  }

  private void redo() {
    if (editor.redo()) {
      mazeOutdated = true;
    } else {
      refuse("There is nothing to redo.");
    }
  }

  private void clear() {
    editor.getLevel().clear();
    levelChanged();
  }

  private void levelChanged() {
    editor.finishStep();
    mazeOutdated = true;
  }

  private void askTitle() {
    Level level = editor.getLevel();
    open(TextDialog.text(game.painter, "Level title:", level.getName(), Level.NAME_LENGTH, game.speaker, title -> {
      level.setName(title);
      levelChanged();
      open(TextDialog.text(game.painter, "Your name:", level.getAuthor(), Level.NAME_LENGTH, game.speaker, author -> {
        level.setAuthor(author);
        levelChanged();
      }));
    }));
  }

  private void editWalls() {
    Level level = editor.getLevel();
    open(new WallDialog(game.painter, level, edited -> {
      level.setImage(edited);
      levelChanged();
    }));
  }

  /** Plays the level as it is; the game comes back here. */
  private void tryOut() {
    game.changeScreen(() -> new GameScreen(game, new Levels.Entry(editor.suggestedNumber(), editor.getLevel(), true), this),
      true);
  }

  private void quit() {
    unlessChanged(() -> game.changeScreen(() -> new MainMenuScreen(game), false));
  }

  /** Does something that drops the level, but asks first if it isn't saved. */
  private void unlessChanged(Runnable action) {
    if (editor.isChanged()) {
      open(new QuestionDialog(game.painter, "The changes to this level aren't saved. Drop them?", action, () -> {
      }));
    } else {
      action.run();
    }
  }

  private void listLevels() {
    listLevels(editor.getNumber());
  }

  /** @param selected the number of the level to select */
  private void listLevels(int selected) {
    open(new LevelListDialog(game.painter, Levels.all(), selected, game.speaker, new LevelListDialog.Actions() {
      @Override
      public void open(Levels.Entry level) {
        unlessChanged(() -> openLevel(level));
      }

      @Override
      public void delete(Levels.Entry level) {
        askDelete(level);
      }

      @Override
      public void export(Levels.Entry level) {
        exportLevel(level);
      }

      @Override
      public void exportAll() {
        exportOwnLevels();
      }

      @Override
      public void importLevels() {
        askImport();
      }
    }));
  }

  /** @param level null for a new one */
  private void openLevel(Levels.Entry level) {
    if (level == null) {
      editor.open(Levels.newLevel(), 0);
    } else {
      editor.open(level.level(), level.number());
    }
    mazeOutdated = true;
  }

  private void askDelete(Levels.Entry level) {
    int number = level.number();
    String text = Levels.isShipped(number)
      ? "Delete your level " + number + "? The one that comes with the game will be back."
      : "Delete level " + number + " for good?";
    open(new QuestionDialog(game.painter, text, () -> {
      if (Levels.delete(number)) {
        editor.fileDeleted(number);
        tell("Level " + number + " is deleted.");
      } else {
        refuse("Level " + number + " can't be deleted.");
      }
      listLevels();
    }, this::listLevels));
  }

  private void save() {
    updateMaze();
    open(TextDialog.number(game.painter, LevelCheck.check(editor.getLevel(), maze), "Save as level number:",
      editor.suggestedNumber(), game.speaker, this::askReplace));
  }

  private void askReplace(int number) {
    if (!editor.replacesOther(number)) {
      saveAs(number);
      return;
    }
    String text = Levels.hasFile(number)
      ? "There is a level " + number + " already. Replace it?"
      : "Level " + number + " comes with the game. Play yours in its place?";
    open(new QuestionDialog(game.painter, text, () -> saveAs(number), () -> {
    }));
  }

  private void saveAs(int number) {
    try {
      editor.save(number);
      tell("Saved as level " + number + ".");
    } catch (IOException e) {
      Gdx.app.error("EditorScreen", "saving level " + number, e);
      refuse("Level " + number + " could not be saved.");
    }
  }

  // --- Export and import ---

  private void exportLevel(Levels.Entry level) {
    int number = level.number();
    String done = number == editor.getNumber() && editor.isChanged()
      ? "Level " + number + " is exported, but without the changes that aren't saved."
      : "Level " + number + " is exported.";
    askExport(Levels.fileName(number), number, () -> TmxFormat.write(level.level()), done);
  }

  private void exportOwnLevels() {
    List<Levels.Entry> own = Levels.all().stream().filter(Levels.Entry::own).toList();
    askExport(LevelExchange.PACK_NAME, editor.getNumber(), () -> LevelExchange.pack(own),
      own.size() == 1 ? "Your level is exported." : "Your " + own.size() + " levels are exported.");
  }

  /** Makes the content of a file to export. */
  private interface Content {
    byte[] make() throws IOException;
  }

  /**
   * Asks where to save an export and does it.
   *
   * @param selected the level to select in the list afterwards
   */
  private void askExport(String name, int selected, Content content, String done) {
    waitForFiles(selected, onAnswer -> game.fileChooser.save("Export", name, onAnswer), files -> {
      try (OutputStream out = new FileOutputStream(files.get(0))) {
        out.write(content.make());
        tell(done);
      } catch (IOException e) {
        Gdx.app.error("EditorScreen", "exporting to " + files.get(0), e);
        refuse("The file could not be written.");
      }
      listLevels(selected);
    });
  }

  private void askImport() {
    waitForFiles(editor.getNumber(), onAnswer -> game.fileChooser.open("Import levels", onAnswer), this::importFiles);
  }

  /**
   * Opens a window of the system and waits for the answer. Without one it
   * goes back to the list.
   */
  private void waitForFiles(int selected, Predicate<Consumer<List<File>>> window, Consumer<List<File>> onFiles) {
    EditorDialog waiting = new WaitDialog(game.painter, () -> listLevels(selected));
    boolean opened = window.test(files -> {
      // The player may have gone on without it.
      if (dialog != waiting) {
        return;
      }
      waiting.dispose();
      dialog = null;
      if (files.isEmpty()) {
        // Not always cancelled: a name with a character like ? or * isn't accepted either.
        tell("No file was chosen, or its name can't be used.");
        listLevels(selected);
      } else {
        onFiles.accept(files);
      }
    });
    if (opened) {
      open(waiting);
    } else {
      refuse("There is still a window open to choose a file.");
      listLevels(selected);
    }
  }

  private void importFiles(List<File> files) {
    LevelExchange.Result result = LevelExchange.importFiles(files, game.fileChooser);
    if (result.added().isEmpty()) {
      refuse(result.describe());
      listLevels();
    } else {
      tell(result.describe());
      listLevels(result.added().get(0));
    }
  }

  /**
   * Files dropped onto the window are imported, too. Not while something
   * is asked: a level could get the number that is about to be saved to.
   */
  @Override
  public void filesDropped(List<File> files) {
    if (dialog == null) {
      command(() -> importFiles(files));
    } else if (dialog instanceof LevelListDialog) {
      dialog.dispose();
      importFiles(files);
    } else {
      refuse("Finish this first, then drop the files again.");
    }
  }

  private void tell(String text) {
    message = text;
    messageTime = MESSAGE_SECONDS;
  }

  private void refuse(String reason) {
    tell(reason);
    game.speaker.play(PcSpeaker.BEEP_CLICK);
  }

  // --- Dialogs ---

  private void open(EditorDialog newDialog) {
    dialog = newDialog;
  }

  /** Once a dialog is closed, it is taken away and what follows done, which may open the next. */
  private void goOnAfterDialog() {
    Runnable afterwards = dialog.afterwards();
    if (afterwards != null) {
      dialog.dispose();
      dialog = null;
      afterwards.run();
    }
  }

  // --- Drawing ---

  @Override
  public void render(float delta) {
    repeatHeldKey(delta);
    messageTime -= delta;
    updateMaze();
    draw(game.batch);
  }

  private void updateMaze() {
    if (mazeOutdated) {
      mazeOutdated = false;
      if (maze != null) {
        maze.dispose();
      }
      maze = new Maze(editor.getLevel());
    }
  }

  private void draw(Batch batch) {
    maze.draw(batch, game.sprites);
    hero.setPositionInTiles(maze.getStartX(), maze.getStartY());
    hero.draw(batch, game.sprites);
    drawCursor(batch);
    drawToolbar(batch);
    drawBottomBar(batch);
    if (dialog != null) {
      dialog.draw(batch);
    }
  }

  /** The cursor, and where the teleport there leads or the one that is being put comes from. */
  private void drawCursor(Batch batch) {
    Level.Thing there = editor.getLevel().thingAt(column, row);
    if (question == Question.TELEPORT_DESTINATION) {
      drawCell(batch, teleportColumn, teleportRow, Ega.slot(5));
    } else if (there != null && there.item().isTeleport()) {
      drawCell(batch, there.destinationColumn(), there.destinationRow(), Ega.slot(5));
    }
    drawCell(batch, column, row, Color.WHITE);
  }

  private void drawCell(Batch batch, int cellColumn, int cellRow, Color color) {
    game.painter.outline(batch, cellColumn * TILE_SIZE, Level.tileY(cellRow) * TILE_SIZE, TILE_SIZE, TILE_SIZE,
      color);
  }

  private void drawToolbar(Batch batch) {
    game.painter.fill(batch, 0, BAR_Y, BAR_WIDTH, BAR_HEIGHT, Color.BLACK);
    for (EditorTool each : EditorTool.values()) {
      float x = TOOLS_X + each.ordinal() * TOOL_STEP;
      if (each == tool) {
        game.painter.outline(batch, x - 2, TOOLS_Y - 2, TILE_SIZE + 4, TILE_SIZE + 4, Color.WHITE);
      }
      if (each == EditorTool.ERASER) {
        game.painter.outline(batch, x + 1, TOOLS_Y + 1, TILE_SIZE - 2, TILE_SIZE - 2, Ega.slot(14));
        game.painter.text(batch, "x", x + (TILE_SIZE - game.painter.width("x")) / 2, TOOLS_Y + 5, Ega.slot(14));
      } else {
        TextureRegion icon = each == EditorTool.HERO ? game.sprites.player[HERO_FRAME]
          : each == EditorTool.WALL ? maze.getWall() : game.sprites.item(each.item);
        batch.draw(icon, x / TILE_SIZE, TOOLS_Y / (float) TILE_SIZE, 1, 1);
      }
    }
    for (EditorButton button : buttons) {
      button.draw(batch);
    }
  }

  private void drawBottomBar(Batch batch) {
    game.painter.fill(batch, 0, StatusLine.BOTTOM_BAR_Y_PX, BAR_WIDTH, TILE_SIZE, Color.BLACK);
    String hint = hint();
    game.painter.text(batch, hint, TOOLS_X, BOTTOM_TEXT_Y, Ega.slot(hasMessage() ? 5 : 15));
    String title = editor.getLevel().getName();
    String level = (editor.getNumber() == 0 ? "new level" : "level " + editor.getNumber()) + (title.isEmpty() ? "" : ": " + title)
      + (editor.isChanged() ? " *" : "");
    float levelX = BAR_WIDTH - TOOLS_X - game.painter.width(level);
    // A long message needs the room.
    if (TOOLS_X + game.painter.width(hint) + BUTTON_GAP < levelX) {
      game.painter.text(batch, level, levelX, BOTTOM_TEXT_Y, Ega.slot(8));
    }
  }

  /** A message is shown unless something is asked. */
  private boolean hasMessage() {
    return messageTime > 0 && question == Question.NONE;
  }

  private String hint() {
    EditorTool pointedAt = dialog == null ? toolAtMouse() : null;
    return switch (question) {
      case NEST_EXIT -> "Which way does the nest open? Press a cursor key.";
      case TELEPORT_SIDE -> "Which side is the teleport open on? Press a cursor key.";
      case TELEPORT_DESTINATION -> "Where does it lead? Click, or cursor keys and Enter. Esc: cancel";
      case NONE -> hasMessage() ? message : pointedAt != null ? pointedAt.label + " (" + pointedAt.keys + ")" : whatIsAtCursor();
    };
  }

  private String whatIsAtCursor() {
    Level level = editor.getLevel();
    Level.Thing there = level.thingAt(column, row);
    EditorTool put = there != null ? EditorTool.of(there.item()) : level.isWall(column, row) ? EditorTool.WALL : null;
    String place = "column " + column + ", row " + row;
    if (put == null) {
      return place;
    }
    return place + ": " + put.label
      + (put.isTeleport() ? ", to column " + there.destinationColumn() + ", row " + there.destinationRow() : "");
  }

  // --- Screen ---

  @Override
  public void show() {
    Gdx.input.setInputProcessor(input);
  }

  @Override
  public void hide() {
    stopDrawing();
    heldKey = Input.Keys.UNKNOWN;
  }

  @Override
  public void dispose() {
    if (dialog != null) {
      dialog.dispose();
    }
    if (maze != null) {
      maze.dispose();
    }
  }
}
