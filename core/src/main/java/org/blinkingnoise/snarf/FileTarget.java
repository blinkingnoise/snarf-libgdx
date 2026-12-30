package org.blinkingnoise.snarf;

import java.io.File;
import java.util.List;

/** A screen that takes files dropped onto the window. */
interface FileTarget {

  void filesDropped(List<File> files);
}
