# snarf

SNARF, an EGA game for the IBM PC written in C by Everett Kaser in 1988, in Java 21 and
[libGDX](https://libgdx.com/). Mazes, graphics, sounds and most of the rules are those of the
original, but it is not an exact port: the speed, the keys and the level to start at can be set, and
there is a level editor.

The original is copyrighted by Everett Kaser, who gives permission to modify and redistribute it
under two conditions: it must never be sold or otherwise profited from, and the sources of
significant modifications are to be sent to him.

What this port adds is under the PolyForm Noncommercial License 1.0.0. The terms of both are in
[LICENSE.md](LICENSE.md).

This project was made with the help of [Claude](https://claude.com).

## Playing

Play it in the browser at [snarf.blinkingnoise.org](https://snarf.blinkingnoise.org)

Start it with `./gradlew lwjgl3:run`, or [in the browser](#in-the-browser).

| Key           | In the game                                  | On the title screen                 |
|---------------|----------------------------------------------|-------------------------------------|
| cursor keys   | move                                         | left / right: the level to start at |
| D / W / A / S | shoot right / up / left / down               |                                     |
| + / -         | faster / slower (1-20, 10 is the original's) | the same                            |
| space         | pause                                        |                                     |
| N             | sound on/off                                 | the same                            |
| K             |                                              | choose the keys                     |
| F1            | end the game and edit the level              | level editor                        |
| Esc           | end the game                                 | quit                                |
| any other key | stop                                         | start (or click)                    |

On a touchscreen there are buttons beside or below the maze: arrows to move, with a stop button in the
middle, and arrows to shoot, which keep shooting while they are held. A finger can slide from one
arrow to the next. The buttons appear with the first touch, on phones and tablets right away, and go
when a key is pressed. The level editor needs a mouse and a keyboard.

„The levels, yours included, are played in the order of their numbers. New ones get a number from 21 on unless you
choose another. After the last one comes the first again.

Settings, high scores and your own levels are kept in `~/.snarf`.

## Level editor

Click on something in the toolbar, then on the field; walls, treasure and the eraser also draw while
you hold the button. The right button erases. A teleport needs one more click for where it leads to.
The bottom bar shows what is at the cursor, or what to do next.

With the keyboard, the cursor keys move the cursor and these keys put something there:

- W: wall, space: erase, H: the hero
- P, then a cursor key: Snarf nest, opening that way
- T, then a cursor key: teleport, open on that side; then the cursor keys and Enter for where it
  leads to
- K: key, L: locked door, F: First Aid station
- C: crown, 1 / 2 / 3: rings of 10 / 5 / 1 points

The commands have buttons, too:

- F1: save. Anything wrong with the level, like treasure out of reach, is listed, but doesn't keep
  you from saving.
- F2: the look of the walls, taken from another level or changed pixel by pixel
- F4: all levels, to open, delete, start, export or import one
- F5: play the level; Esc comes back to the editor
- U / R: undo / redo
- N: title and author
- F8: clear the level but for the outer walls and the hero
- Esc: back to the title screen

A level saved with the number of one that comes with the game takes its place, until it is deleted.

### Passing levels on

In the list of levels (F4):

- E: export the selected level as a `.tmx` file
- A: export all your own levels as one ZIP file
- I: import such files, or `SNARFLEV.nnn` files of the registered version 2.60. Files can also be
  dropped onto the window.

An import never replaces a level: if a number is taken, the level gets the next free one. Levels you already have are
skipped.

Version 2.60 (1992) is shareware and may only be passed on unaltered, so levels imported from it must
not be passed on; mind that "export all" includes them.

On Linux the windows to choose a file need zenity, kdialog or something like it.

### The files of the levels

All levels are maps of the [Tiled](https://www.mapeditor.org) map editor, 41 by 21 tiles, and can be
edited there, too:

- The top row is left empty for the status line, and the frame is just to look at.
- The tileset "map" has everything but the walls, "walls" the look of the walls. On which layer
  something is doesn't matter.
- The map properties `startX` and `startY` are where the hero starts, `teleport.X.Y` = `X,Y` is
  where the teleport at X,Y leads to. Here Y counts from the bottom up, 1 being the last row of
  the field. `name` and `author` are the title and the author.

The levels that come with the game are `assets/levelNN.tmx`. They and the sprites were converted from
the original's sources; the font is the one of libGDX.

## In the browser

`./gradlew web:gdx_teavm_web_js_run` builds the web version and serves it at `http://localhost:8080`.
To publish it, put the folder `web/build/dist/js/webapp` on a web server; opened as a file, the page
doesn't work.

- Levels, settings and high scores are kept in the browser. They are gone when the data of the
  website is deleted, so export the levels you want to keep.
- There is sound only after the first key or click.

## Building

The modules are `core` (the game), `lwjgl3` (the desktop) and `web` (the browser, using
[gdx-teavm](https://github.com/xpenatan/gdx-teavm)).

- `./gradlew lwjgl3:jar`: the runnable jar, in `lwjgl3/build/libs`
- `./gradlew web:gdx_teavm_web_js_build`: the web version, in `web/build/dist/js/webapp`
