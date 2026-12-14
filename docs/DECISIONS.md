# Technical decisions

## Opening and switching puzzles

After the first-run guide, Upstream opens the last puzzle directly. The board header opens
the puzzle catalog. [App.kt](../app/src/main/java/dev/dkarski/upstream/ui/App.kt) keeps the screen
and back navigation together so the guide can return to the game on first launch or to Settings later.

## Saving progress

[PuzzleStore](../app/src/main/java/dev/dkarski/upstream/data/PuzzleStore.kt) keeps a separate file
for each puzzle and a pointer to the last one opened. Stable puzzle IDs connect saved games to the
[level data](levels/SOURCE.md). Changing an ID would break that connection.

The move history belongs to the current attempt. The solved flag survives a restart.
Writes go to a temporary file before replacement, with a backup for recovery.

## E Ink and controls

Tap a piece and then its destination to move without following a moving image on E Ink.
Dragging is optional. Keep controls legible in black and white and use static feedback.
Use Mudita Mindful Design components where available.

## Offline use

The app needs no network permission. It bundles [translations](TRANSLATIONS.md) and
[library notices](licenses/README.md). Contact opens the user's email app and the tip jar
displays a QR code. See the [Privacy Policy](PRIVACY_POLICY.md).
