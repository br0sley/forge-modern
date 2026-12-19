# Forge Modern on Apple Silicon

Run from the repository root. The local toolchain uses Amazon Corretto 17 and Maven 3.9.11 under `~/.local/forge-modern`. On another Mac, export JAVA_HOME for a JDK 17 and put Maven on PATH. The initial build needs network access to Maven repositories.

```sh
./mobile-mac.sh                         # compile and launch at 1152 × 576
./mobile-mac.sh --build                 # compile only
./mobile-mac.sh --run                   # reopen the last build
./mobile-mac.sh --run landscape width=1200 height=540
./mobile-mac.sh --run portrait width=400 height=800
```

Each launch copies compiled classes into a temporary session directory. Rebuilding leaves a running session on its current code. Quit and relaunch to see changes. Run the full command after source changes. The launcher uses the Maven reactor to resolve sibling modules, reads the Java options from the mobile development POM and runs forge.app.Main using the built-in asynchronous GLFW support from forge-gui-mobile-dev so it can find ../forge-gui/res. It bypasses Launch4j's Intel Windows packaging utility. This compile loop skips Checkstyle and does not run tests or build an APK.

## Visual checks

Start a Constructed match against the AI. Compare a short hand, seven cards and an overflowing hand. Check overlap selection, scrolling, long press, legal actions, tapping, combat, counters, damage, attached cards and face-down cards. Switch between hand and graveyard with compact tabs on and off. Verify that the opponent’s hidden cards remain hidden. Test with and without downloaded card pictures. The desktop client uses its own image cache. Confirm touch targets and performance on Android before release.

## Inspect a rendered frame

With one client running via this script, run `./mobile-mac.sh --capture` from the repository root in a second terminal. The command waits up to 15 seconds and prints the path to the new PNG. It reads only Forge's rendered content, including any visible cards and player names. Each successful request replaces `forge-gui-mobile-dev/target/capture/latest.png` locally. Nothing is uploaded. The flag `-Dforge.capture=true` enables the listener only for the development launcher. Android is unaffected.

## Portrait preview

Use `./mobile-mac.sh --run portrait width=375 height=750` after a build. In another terminal run `./mobile-mac.sh --capture portrait` for that window. With the explicit portrait flag the launcher watches `target/capture-portrait` separately from the landscape client. Keep only one client per orientation. Both use the same local preferences and decks.

## Landscape hand comparison

Run `FORGE_COMPARE=true ./mobile-mac.sh --run landscape width=1100 height=550` to open a separate comparison window. Use `./mobile-mac.sh --capture compare` to capture it. Use only one window per capture target.

In a two-player match against the AI, open your hand with the hand icon. Check that the hand runs horizontally across the bottom right with both battlefield rows to its left, hover previews open over the battlefield, and larger hands scroll. In portrait the hand stays below the battlefield.
