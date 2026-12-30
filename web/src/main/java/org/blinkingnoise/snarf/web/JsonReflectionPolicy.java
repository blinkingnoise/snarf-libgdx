package org.blinkingnoise.snarf.web;

import org.teavm.extension.Autoregistered;
import org.teavm.extension.spi.reflection.SimpleReflectionPolicy;

/** Tells TeaVM what the game reads and writes as JSON by reflection: the high scores. */
@Autoregistered
public class JsonReflectionPolicy extends SimpleReflectionPolicy {
  @Override
  protected void setup() {
    selectClass("org.blinkingnoise.snarf.HighScores$Entry").foundByName().reflectableMembers(member -> true);
  }
}
