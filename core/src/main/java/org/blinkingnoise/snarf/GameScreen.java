package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.List;
import java.util.Set;

/**
 * The screen of a running game: it passes on keys and time to the
 * {@link Gameplay} and draws it, and has the name input for the high
 * scores. The level editor uses it to try out a level, too.
 */
public class GameScreen extends ScreenAdapter {

  // Modifiers and lock keys never put a key into the BIOS keyboard buffer
  // the original reads, so they neither start nor stop anything.
  static final Set<Integer> MODIFIER_KEYS = Set.of(
    Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT, Input.Keys.CONTROL_LEFT, Input.Keys.CONTROL_RIGHT,
    Input.Keys.ALT_LEFT, Input.Keys.ALT_RIGHT, Input.Keys.SYM, Input.Keys.CAPS_LOCK, Input.Keys.NUM_LOCK,
    Input.Keys.SCROLL_LOCK);

  private final Snarf game;
  // The editor that tries out a level, null for a real game.
  private final EditorScreen editor;
  private final GameClock clock = new GameClock();
  private final Gameplay play;
  // Asks for the name once the game is over, if there is a new high score.
  private NameEntry nameEntry;

  // The buttons for the touchscreen do the same as the keys.
  private final TouchControls.KeyTarget touchKeys = new TouchControls.KeyTarget() {
    @Override
    public void key(int keycode) {
      onKeyDown(keycode);
    }

    @Override
    public void typed(char character) {
      onKeyTyped(character);
    }
  };

  // Key presses as events, like the original's keyboard buffer.
  private final InputAdapter keyHandler = new InputAdapter() {
    @Override
    public boolean keyDown(int keycode) {
      if (!MODIFIER_KEYS.contains(keycode)) {
        game.touchControls.keyboardUsed();
        onKeyDown(keycode);
      }
      return true;
    }

    @Override
    public boolean keyTyped(char character) {
      onKeyTyped(character);
      return true;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
      boolean taken = game.touchControls.touchDown(screenX, screenY, pointer, touchKeys);
      if (!taken && game.touchControls.isVisible() && nameEntry == null && play.isWaiting()) {
        onKeyDown(TouchControls.ANY_KEY);
      }
      return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
      game.touchControls.touchDragged(screenX, screenY, pointer, touchKeys);
      return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
      game.touchControls.touchUp(pointer);
      return true;
    }

    @Override
    public boolean touchCancelled(int screenX, int screenY, int pointer, int button) {
      return touchUp(screenX, screenY, pointer, button);
    }
  };

  /**
   * @param levels all levels there are
   * @param first  which of them to start at
   */
  public GameScreen(Snarf game, List<Levels.Entry> levels, int first) {
    this(game, levels, first, null);
  }

  /** To try out a level; when it is over, the editor comes back and there is no high score. */
  GameScreen(Snarf game, Levels.Entry level, EditorScreen editor) {
    this(game, List.of(level), 0, editor);
  }

  private GameScreen(Snarf game, List<Levels.Entry> levels, int first, EditorScreen editor) {
    this.game = game;
    this.editor = editor;
    play = new Gameplay(game, levels, first);
  }

  private void onKeyDown(int keycode) {
    if (nameEntry != null) {
      if (nameEntry.keyDown(keycode)) {
        leave();
      }
    } else if (editor != null && (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.F1)) {
      leave();
    } else if (keycode == Input.Keys.F1 && play.phase == Gameplay.Phase.PLAYING) {
      game.changeScreen(() -> new EditorScreen(game, play.level), false);
    } else {
      play.keyDown(keycode);
    }
  }

  private void onKeyTyped(char character) {
    if (nameEntry != null) {
      nameEntry.keyTyped(character);
    } else {
      play.keyTyped(character);
    }
  }

  /** Back to where the game was started from. */
  private void leave() {
    game.changeScreen(() -> editor != null ? editor : new MainMenuScreen(game), false);
  }

  @Override
  public void render(float delta) {
    if (nameEntry == null) {
      clock.update(delta, game.settings.getSpeed(), play::timerTick, play::frame);
      if (play.phase == Gameplay.Phase.FINISHED) {
        finish();
      }
    }
    draw(game.batch);
  }

  private void finish() {
    HighScores.Entry entry = editor != null ? null : game.highScores.insert(play.score);
    if (entry != null) {
      nameEntry = new NameEntry(entry, game.speaker);
      game.touchControls.setPanel(TouchControls.Panel.NAME);
    } else {
      leave();
    }
  }

  // --- Drawing ---

  private void draw(Batch batch) {
    drawField(batch);
    drawBars(batch);
  }

  private void drawField(Batch batch) {
    play.maze.draw(batch, game.sprites);
    play.player.draw(batch, game.sprites);
    if (play.shot != null) {
      play.shot.draw(batch, game.sprites);
    }
    for (Bug bug : play.bugs) {
      bug.draw(batch, game.sprites);
    }
    if (nameEntry != null) {
      nameEntry.draw(batch, game.painter);
    }
  }

  /** The status line and what is shown in the bottom bar. */
  private void drawBars(Batch batch) {
    play.statusLine().draw(batch, game.painter);
    if (nameEntry != null) {
      return;
    }
    switch (play.phase) {
      // As 2.60 shows the level's title and author until the game goes on (snarf.exe 0:3f97).
      case LEVEL_START -> drawNames(batch);
      case PAUSED, GAME_OVER_PROMPT, FINISHED -> drawPressAKey(batch);
      default -> {
      }
    }
  }

  /** The level's title and author in the bottom bar; 2.60 shows them above the field. */
  private void drawNames(Batch batch) {
    float y = StatusLine.BOTTOM_BAR_Y_PX + 4;
    if (!play.level.name().isEmpty()) {
      game.painter.text(batch, play.level.name(), 0x3d + 8, y, Ega.slot(3), Color.BLACK);
    }
    if (!play.level.author().isEmpty()) {
      float x = 0x1c2 + 8;
      game.painter.text(batch, game.painter.shorten(play.level.author(), 41 * Snarf.TILE_SIZE - 8 - x), x, y, Ega.slot(3),
        Color.BLACK);
    }
  }

  /**
   * pause()'s "...press a key..." (MAIN.C:178-184) in the middle of the
   * bottom bar: colour 15 on colour 9.
   */
  private void drawPressAKey(Batch batch) {
    String prompt = game.touchControls.isVisible() ? "...touch to go on..." : "...press a key...";
    float x = (41 * Snarf.TILE_SIZE - game.painter.width(prompt)) / 2;
    game.painter.text(batch, prompt, x, StatusLine.BOTTOM_BAR_Y_PX + 4, Ega.slot(15), Ega.slot(9));
  }

  // --- Screen ---

  @Override
  public void show() {
    Gdx.input.setInputProcessor(keyHandler);
    game.touchControls.setPanel(TouchControls.Panel.GAME);
  }

  @Override
  public void dispose() {
    play.dispose();
    if (nameEntry != null) {
      // With the name complete, or as far as it was typed when the window is closed.
      game.highScores.save();
    }
    // The program ends while a level is tried out: the editor behind it, too.
    if (editor != null && game.getScreen() == this) {
      editor.dispose();
    }
  }
}
