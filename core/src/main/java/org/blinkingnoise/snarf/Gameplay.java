package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A game from its first level to its end, without the screen around it.
 * <p>
 * The rules are those of 1988 - see move_man(), move_shot(), move_bug() and
 * make_bug() (MOVE.C) and the main loop (MAIN.C:24-128) - with a few things
 * from the registered version 2.60: the speed and the keys can be set (see
 * {@link Settings}), Esc only ends the game, and a Snarf without a way to
 * the man dies after 100 frames.
 */
final class Gameplay implements Disposable {

  enum Phase {
    PLAYING, PAUSED, FIRST_AID, LEVEL_BONUS, LEVEL_START, GAME_OVER_DELAY, GAME_OVER_PROMPT,
    /** The game is over and its last prompt answered: on to the high scores. */
    FINISHED
  }

  // Being tagged with none left ends the game.
  private static final int MAX_TAGS = 50;
  private static final int MAX_BUGS = 10;
  // How long the man blinks once he is tagged to death.
  private static final int DEATH_FRAMES = 14;
  private static final int GAME_OVER_DELAY_TICKS = 18;
  // How many frames a Snarf lives without a way to the man, as in 2.60
  // (snarf.exe 0:5eda).
  private static final int LOST_FRAMES = 100;
  // A Snarf comes in one of so many frames, as often as with okbugmake and
  // bugmaketime (MAIN.C:42-53).
  private static final int SPAWN_FRAMES = 20;

  private final Snarf game;
  private final List<Levels.Entry> levels;
  private final Random random = new Random();

  Phase phase = Phase.PLAYING;
  Levels.Entry level;
  Maze maze;
  final Player player = new Player();
  /** The shot in flight, or null. */
  Shot shot;
  final List<Bug> bugs = new ArrayList<>();

  // What the treasure picked up on this level is worth, what the last
  // finished level added to the score, and the score (see SNARF.DOC, "Across
  // the top of the display").
  private long points = 0;
  private long levelScore = 0;
  long score = 0;
  // The best entry of the list when the game starts, raised when it ends
  // above that.
  private long highScore;
  private int tagCount = MAX_TAGS;
  // The tag count to restore once the level bonus has counted it down.
  private int tagCountBeforeBonus;
  private boolean dying = false;
  // What is left of the time the man blinks or the game stands still at the end.
  private int countdown = 0;

  // The key pressed last.
  private int lastKey = Input.Keys.UNKNOWN;
  // Whether a key was pressed that stops the man, taken with the next frame.
  private boolean stopPending = false;

  /**
   * @param levels the levels to play, one after the other; after the last one
   *               comes the first again, but a single one is only tried out
   * @param first  which of them is the first
   */
  Gameplay(Snarf game, List<Levels.Entry> levels, int first) {
    this.game = game;
    this.levels = levels;
    highScore = game.highScores.best();
    startLevel(first);
  }

  /** Starts a level with the man at its start; score and tags carry over. */
  private void startLevel(int index) {
    dispose();
    level = levels.get(index);
    maze = new Maze(level.level());
    shot = null;
    bugs.clear();
    player.setPositionInTiles(maze.getStartX(), maze.getStartY());
    player.setDirection(MovingDirection.RIGHT);
    player.setNextDirection(null);
    player.setStopped(true);
    player.setHasKey(false);
  }

  StatusLine statusLine() {
    // Below 0 the man is dying.
    return new StatusLine(Math.max(tagCount, 0), points, levelScore, score, level.number(), highScore);
  }

  // --- Keys ---

  /**
   * A key that ends a wait does nothing else, only one that is held goes on
   * to move or fire. While the tags are counted keys are ignored.
   */
  void keyDown(int keycode) {
    lastKey = keycode;
    switch (phase) {
      case PLAYING -> playingKey(keycode);
      case PAUSED, LEVEL_START -> phase = Phase.PLAYING;
      case GAME_OVER_PROMPT -> phase = Phase.FINISHED;
      default -> {
      }
    }
  }

  /**
   * Esc ends the game; the game keys (see {@link Settings}) set the way to
   * go or fire; N switches the sound, the space bar pauses, any other key
   * stops the man.
   */
  private void playingKey(int keycode) {
    MovingDirection direction = game.settings.moveDirection(keycode);
    MovingDirection fireDirection = game.settings.fireDirection(keycode);
    if (keycode == Input.Keys.ESCAPE) {
      quitGame();
    } else if (direction != null) {
      stopPending = false;
      player.setNextDirection(direction);
    } else if (fireDirection != null) {
      if (shot == null) {
        fire(fireDirection);
      } else {
        game.speaker.play(PcSpeaker.BEEP_CLICK);
      }
    } else if (keycode == Input.Keys.N) {
      game.speaker.toggleEnabled();
    } else if (keycode == Input.Keys.SPACE) {
      phase = Phase.PAUSED;
    } else {
      // The keys for the speed are only known by the character typed, which
      // comes after this event, so the stop waits for it.
      stopPending = true;
    }
  }

  /** The character a key typed, which comes after {@link #keyDown}. */
  void keyTyped(char character) {
    if (phase == Phase.PLAYING && game.changeSpeed(character)) {
      stopPending = false;
    }
  }

  /** Unlike being tagged to death, this doesn't add the points of the level, as in 2.60 (snarf.exe 0:3806). */
  private void quitGame() {
    player.setStopped(true);
    gameOver();
  }

  /**
   * The way of the key pressed last, while it is held: like the typematic
   * repeat, it counts as pressed again every frame.
   */
  private MovingDirection whileHeld(MovingDirection direction) {
    boolean held = Gdx.input.isKeyPressed(lastKey) || game.touchControls.isHeld(lastKey);
    return direction != null && held ? direction : null;
  }

  /** Whether the game waits for a key to go on. */
  boolean isWaiting() {
    return phase == Phase.PAUSED || phase == Phase.LEVEL_START || phase == Phase.GAME_OVER_PROMPT;
  }

  // --- Time ---

  /**
   * Once per timer tick. What the player only waits for goes at this pace,
   * whatever the speed of the game: first aid and the level bonus counting
   * the tags, one a tick, and the pause at the end.
   */
  void timerTick() {
    switch (phase) {
      case FIRST_AID -> countFirstAid();
      case LEVEL_BONUS -> countLevelBonus();
      case GAME_OVER_DELAY -> {
        if (--countdown <= 0) {
          phase = Phase.GAME_OVER_PROMPT;
        }
      }
      default -> {
      }
    }
  }

  /** One frame of the game. */
  void frame() {
    if (phase != Phase.PLAYING) {
      return;
    }
    if (dying) {
      blink();
    } else {
      movePlayer();
    }
    // Once he has left the level or reached a First Aid station, nothing else moves.
    if (phase != Phase.PLAYING) {
      return;
    }
    updateShot();
    findWaysToMan();
    updateBugs();
    if (!dying && random.nextInt(SPAWN_FRAMES) == 0) {
      spawnBug();
    }
    MovingDirection fireDirection = whileHeld(game.settings.fireDirection(lastKey));
    if (fireDirection != null && shot == null) {
      fire(fireDirection);
    }
  }

  // --- The man ---

  private void movePlayer() {
    if (stopPending) {
      stopPending = false;
      player.requestStop();
    }
    MovingDirection held = whileHeld(game.settings.moveDirection(lastKey));
    if (held != null) {
      player.setNextDirection(held);
    }

    if (player.isAlignedToGrid() && !player.isStopped()) {
      if (maze.isExit(player.getTileX(), player.getTileY(), player.getDirection())) {
        startLevelBonus();
        return;
      }
      if (!canMove(player.getDirection())) {
        player.setStopped(true);
      }
    }
    if (!player.isStopped()) {
      player.step();
      if (player.isAlignedToGrid()) {
        teleport();
        takeThing();
      }
    }

    MovingDirection next = player.getNextDirection();
    if (player.isAlignedToGrid() && player.isStopRequested()) {
      // He keeps facing the way he went.
      player.setStopped(true);
      player.setNextDirection(null);
    } else if (next != null && (player.isAlignedToGrid() || next == player.getDirection().opposite())) {
      // Between two cells he can only turn back.
      player.setDirection(next);
      player.setNextDirection(null);
      player.setStopped(false);
    }
  }

  private boolean canMove(MovingDirection direction) {
    return maze.canManEnter(player.getTileX() + direction.dx, player.getTileY() + direction.dy, direction,
      player.hasKey());
  }

  /**
   * A teleport takes the man to its destination, but only when he comes into
   * it, going the way into its opening: if he is put onto another one, he
   * stays there.
   */
  private void teleport() {
    Level.Thing thing = maze.thingAt(player.getTileX(), player.getTileY());
    if (thing != null && thing.item().isTeleport() && player.getDirection() == thing.item().direction) {
      player.setPositionInTiles(thing.destinationColumn(), Level.tileY(thing.destinationRow()));
      // Beeps even if it leads nowhere.
      game.speaker.play(PcSpeaker.BEEP_TELEPORT);
    }
  }

  /** Picks up what is on the man's cell, or uses it. */
  private void takeThing() {
    int x = player.getTileX();
    int y = player.getTileY();
    Level.Thing thing = maze.thingAt(x, y);
    if (thing == null) {
      return;
    }
    Item item = thing.item();
    if (item.points > 0) {
      points += item.points;
      game.speaker.play(PcSpeaker.BEEP_GOODIES);
      maze.remove(x, y);
    } else if (item == Item.FIRST_AID) {
      phase = Phase.FIRST_AID;
    } else if (item == Item.KEY && !player.hasKey()) {
      player.setHasKey(true);
      game.speaker.play(PcSpeaker.BEEP_GOODIES);
      maze.remove(x, y);
    } else if (item == Item.LOCK && player.hasKey()) {
      player.setHasKey(false);
      game.speaker.play(PcSpeaker.BEEP_LOCK);
      maze.remove(x, y);
    }
  }

  // --- First aid and level bonus ---

  /** One tick of a First Aid station, which gives a tag each until they are full, and is gone then. */
  private void countFirstAid() {
    if (tagCount < MAX_TAGS) {
      tagCount++;
      countingTone();
    } else {
      maze.remove(player.getTileX(), player.getTileY());
      phase = Phase.PLAYING;
    }
  }

  /** The tone while the tags are counted, higher the more there are. */
  private void countingTone() {
    // It ends by itself if no other tick follows.
    game.speaker.play(Math.max(MAX_TAGS - tagCount, 1) * 300, 2);
  }

  private void startLevelBonus() {
    player.setStopped(true);
    tagCountBeforeBonus = tagCount;
    levelScore = 0;
    phase = Phase.LEVEL_BONUS;
  }

  /**
   * One tick of the level bonus: the tag count runs down to 0, and each time
   * the level's points are added to the level score and the score - tags + 1
   * times in all (MOVE.C:345-372).
   */
  private void countLevelBonus() {
    if (tagCount >= 0) {
      countingTone();
      levelScore += points;
      score += points;
      tagCount--;
      return;
    }
    points = 0;
    tagCount = tagCountBeforeBonus;
    if (levels.size() == 1) {
      phase = Phase.FINISHED;
    } else {
      startLevel((levels.indexOf(level) + 1) % levels.size());
      phase = Phase.LEVEL_START;
    }
  }

  // --- Tags and the end ---

  private void tagPlayer() {
    tagCount--;
    if (tagCount < 0) {
      game.speaker.play(PcSpeaker.BEEP_DEAD);
      dying = true;
      countdown = DEATH_FRAMES;
    } else {
      game.speaker.play(PcSpeaker.BEEP_TAG);
    }
  }

  /** The points collected on this level count once in the end, as if no tag were left. */
  private void blink() {
    player.setStopped(true);
    player.toggleVisible();
    if (--countdown <= 0) {
      levelScore = points;
      score += points;
      points = 0;
      gameOver();
    }
  }

  private void gameOver() {
    highScore = Math.max(highScore, score);
    phase = Phase.GAME_OVER_DELAY;
    countdown = GAME_OVER_DELAY_TICKS;
  }

  // --- The shot ---

  /** Fires from the man's cell, whichever way he goes. */
  private void fire(MovingDirection direction) {
    shot = new Shot(player.getTileX(), player.getTileY(), direction);
  }

  private void updateShot() {
    if (shot == null) {
      return;
    }
    MovingDirection direction = shot.getDirection();
    if (shot.isAlignedToGrid() && maze.isWall(shot.getTileX() + direction.dx, shot.getTileY() + direction.dy)) {
      shot = null;
      return;
    }
    shot.step();

    for (Bug bug : bugs) {
      if (bug.getState() == Bug.State.ACTIVE && distance(shot, bug) < 5) {
        killBug(bug);
        shot = null;
        return;
      }
    }
  }

  private static int distance(GridObject a, GridObject b) {
    return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY());
  }

  // --- Snarfs ---

  private void updateBugs() {
    for (Bug bug : bugs) {
      if (bug.getState() == Bug.State.ACTIVE) {
        updateActiveBug(bug);
      } else {
        bug.tickCountdown();
      }
    }
    bugs.removeIf(Bug::isGone);
  }

  private void killBug(Bug bug) {
    bug.startDying();
    game.speaker.play(PcSpeaker.BEEP_KILL);
  }

  private boolean isLegalBugMove(int tileX, int tileY, MovingDirection direction) {
    return maze.isFree(tileX + direction.dx, tileY + direction.dy);
  }

  private boolean hasLegalBugMove(int tileX, int tileY) {
    for (MovingDirection direction : MovingDirection.values()) {
      if (isLegalBugMove(tileX, tileY, direction)) {
        return true;
      }
    }
    return false;
  }

  /** A random way that is free; there must be one, see {@link #hasLegalBugMove}. */
  private MovingDirection randomLegalBugMove(int tileX, int tileY) {
    MovingDirection direction;
    do {
      direction = MovingDirection.values()[random.nextInt(4)];
    } while (!isLegalBugMove(tileX, tileY, direction));
    return direction;
  }

  /**
   * A step of a Snarf, after move_bug() (MOVE.C:249-325): it advances, then,
   * once on a cell, decides where to go next - hunting the man, evading an
   * incoming shot, or wandering randomly. Without a way to the man it dies
   * after LOST_FRAMES frames; in 1988 that took 50 cells, twice as long.
   * <p>
   * The way to the man is the one from the cell the bug was on before this
   * step. After a step right or up onto a new cell that is still the previous
   * cell's, as in the original. This is no oversight: with the way from the
   * new cell the Snarfs would get to the man four times as often.
   */
  private void updateActiveBug(Bug bug) {
    if (bug.isLostFor(LOST_FRAMES)) {
      killBug(bug);
      return;
    }
    MovingDirection hunted = bug.getWayToMan();
    if (!bug.isAlignedToGrid() || hasLegalBugMove(bug.getTileX(), bug.getTileY())) {
      bug.step();
    }
    if (!bug.isAlignedToGrid()) {
      return;
    }
    int tileX = bug.getTileX();
    int tileY = bug.getTileY();

    if (!hasLegalBugMove(tileX, tileY)) {
      // A nest that opens into a dead end, which the mazes of 1988 don't
      // have: the bug is stuck until it gives up as lost.
      checkTagPlayer(bug);
      return;
    }

    if (hunted != null && isLegalBugMove(tileX, tileY, hunted)) {
      bug.setDirection(hunted);
    } else if (!isLegalBugMove(tileX, tileY, bug.getDirection())) {
      bug.setDirection(randomLegalBugMove(tileX, tileY));
    }

    if (isShotThreat(bug)) {
      MovingDirection original = bug.getDirection();
      MovingDirection candidate = random.nextBoolean() ? original.turnLeft() : original.turnRight();
      if (!isLegalBugMove(tileX, tileY, candidate)) {
        candidate = candidate.opposite();
        if (!isLegalBugMove(tileX, tileY, candidate)) {
          candidate = original.opposite();
          if (!isLegalBugMove(tileX, tileY, candidate)) {
            candidate = original;
          }
        }
      }
      bug.setDirection(candidate);
    } else if (random.nextInt(10) > 7) {
      bug.setDirection(randomLegalBugMove(tileX, tileY));
    }

    checkTagPlayer(bug);
  }

  /** Whether the shot comes towards a bug (MOVE.C:290-306). */
  private boolean isShotThreat(Bug bug) {
    if (shot == null) {
      return false;
    }
    boolean inLine = bug.getDirection().dx != 0 ? shot.getY() == bug.getY() : shot.getX() == bug.getX();
    return inLine && shot.getDirection() == bug.getDirection().opposite();
  }

  /** Only a bug on a cell tags the man, but several can in the same frame. */
  private void checkTagPlayer(Bug bug) {
    if (!dying && distance(bug, player) < 13) {
      tagPlayer();
    }
  }

  /**
   * Works out every bug's way to the man, before any of them moves. Of
   * several on one cell only the last one finds it, as in the original; if
   * all did, they would get to the man twice as often.
   */
  private void findWaysToMan() {
    MovingDirection[][] ways = maze.waysTo(player.getTileX(), player.getTileY());
    for (int i = bugs.size() - 1; i >= 0; i--) {
      Bug bug = bugs.get(i);
      bug.setWayToMan(null);
      if (bug.getState() == Bug.State.ACTIVE) {
        bug.setWayToMan(ways[bug.getTileX()][bug.getTileY()]);
        ways[bug.getTileX()][bug.getTileY()] = null;
      }
    }
  }

  /**
   * Lets a Snarf out of the nest closest to the man, or in one of five cases
   * out of another one (make_bug(), MOVE.C:483-514).
   */
  private void spawnBug() {
    List<Maze.Nest> nests = maze.getNests();
    if (nests.isEmpty() || bugs.size() >= MAX_BUGS) {
      return;
    }
    MovingDirection[][] ways = maze.waysTo(player.getTileX(), player.getTileY());
    int nearest = 0;
    int nearestDistance = Integer.MAX_VALUE;
    for (int i = 0; i < nests.size(); i++) {
      int distance = distanceToMan(nests.get(i), ways);
      if (distance < nearestDistance) {
        nearestDistance = distance;
        nearest = i;
      }
    }
    int chosen = nearest;
    if (nests.size() > 1 && random.nextInt(10) > 7) {
      // Any but the nearest.
      chosen = (nearest + 1 + random.nextInt(nests.size() - 1)) % nests.size();
    }
    Maze.Nest nest = nests.get(chosen);
    bugs.add(new Bug(nest.tileX(), nest.tileY(), nest.direction()));
  }

  /** The number of steps from a nest to the man, a very high one if there is no way. */
  private int distanceToMan(Maze.Nest nest, MovingDirection[][] ways) {
    int x = nest.tileX();
    int y = nest.tileY();
    int steps = 0;
    while (x != player.getTileX() || y != player.getTileY()) {
      MovingDirection way = ways[x][y];
      if (way == null) {
        return Integer.MAX_VALUE;
      }
      x += way.dx;
      y += way.dy;
      steps++;
    }
    return steps;
  }

  @Override
  public void dispose() {
    if (maze != null) {
      maze.dispose();
    }
  }
}
