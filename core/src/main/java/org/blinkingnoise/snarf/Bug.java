package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.g2d.Batch;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * Bug ("Snarf") state, ported from {@code bugtype}/{@code move_bug()}
 * (MOVE.C:240-326). A bug always advances in its current direction every
 * tick (no "stopped" flag like {@link Player}); direction changes only get
 * decided at grid alignment, in the {@link Gameplay}.
 * <p>
 * {@link State} folds the original's overloaded {@code dir} field (-1 dead,
 * 4 "coming alive", 5-15 spawn countdown, 0-3 moving, 16-20 death countdown)
 * into explicit states plus a countdown; the original's dir value (and so
 * its sprite) follows from the countdown, see {@link #draw(Batch, Sprites)}.
 */
public class Bug extends GridObject {

  public static final int STEP_PX = 4;
  public static final int SPAWN_TICKS = 12;
  public static final int DYING_TICKS = 5;

  public enum State { SPAWNING, ACTIVE, DYING }

  private State state = State.SPAWNING;
  private MovingDirection direction;
  private int countdown = SPAWN_TICKS;
  private int lost = 0;
  // The way to the man, worked out anew every frame; null if there is none.
  private MovingDirection wayToMan;

  /** @param direction the way out of its nest, which it takes once it is alive */
  public Bug(int tileX, int tileY, MovingDirection direction) {
    super(tileX * TILE_SIZE, tileY * TILE_SIZE);
    this.direction = direction;
  }

  public void step() {
    move(direction, STEP_PX);
  }

  public State getState() {
    return state;
  }

  /** Ticks down the time it takes to come alive or to die. */
  public void tickCountdown() {
    countdown--;
    if (state == State.SPAWNING && countdown <= 0) {
      state = State.ACTIVE;
    }
  }

  /** Whether it is dead and nothing is left of it. */
  public boolean isGone() {
    return state == State.DYING && countdown <= 0;
  }

  /** Ported from bang_bug() (MOVE.C:473-480): shot hit or lost-timeout. */
  public void startDying() {
    this.state = State.DYING;
    this.countdown = DYING_TICKS;
  }

  public MovingDirection getDirection() {
    return direction;
  }

  public void setDirection(final MovingDirection direction) {
    this.direction = direction;
  }

  /** Counts the frames it has had no way to the man; true once that are more than {@code limit}. */
  public boolean isLostFor(int limit) {
    lost = wayToMan != null ? 0 : lost + 1;
    return lost > limit;
  }

  public MovingDirection getWayToMan() {
    return wayToMan;
  }

  public void setWayToMan(MovingDirection wayToMan) {
    this.wayToMan = wayToMan;
  }

  /**
   * Ported from show_bug() (MOVE.C:8-16), which picks the sprite from the
   * bug's dir field: bang[dir-16] while dying, otherwise bug1[dir & 7].
   */
  void draw(Batch batch, Sprites sprites) {
    draw(batch, switch (state) {
      // dir counts 15 down to 4 while coming alive (countdown 12..1), so
      // the frames run 7-4 (the spiral grows), 3-0 (the bug spins
      // through all four directions), 7-4 again.
      case SPAWNING -> sprites.bugs[(countdown + 3) & 7];
      // Frames 0-3 are right/up/left/down, the same order as the
      // MovingDirection ordinals.
      case ACTIVE -> sprites.bugs[direction.ordinal()];
      // dir counts 20 down to 16 (countdown 5..1). dir 20 would read
      // bang[4], one past the end of the array - the original draws
      // whatever follows in memory there. A shot kill decrements it in
      // the same tick, so only a bug giving up while lost ever shows it
      // for a tick; bang[3] stands in for it.
      case DYING -> sprites.bangs[Math.min(countdown, 4) - 1];
    });
  }
}
