# KeyboardMouseRecognition

A Windows desktop app that learns the keyboard and mouse tasks you repeat and offers to finish them for you.

CSCI-4830 Introduction to Software Engineering, Fall 2026, Team 1.

## What it does

Many everyday computer tasks are the same sequence of clicks and keystrokes repeated over and over. KeyboardMouseRecognition watches for those repeats. Once it has seen a sequence enough times, it recognizes when you start it again, shows a small popup asking whether to finish it, and, if you approve, replays the rest of the sequence for you.

Unlike macro recorders, you don't have to set anything up. The app learns workflows from how you already work.

## How it works

1. **Record:** `InputTracker` captures keyboard and mouse input as `Action` objects, including the delay between actions and the active window.
   - Pressing a key and releasing it are recorded as **two separate actions** (`KEY_PRESS` and `KEY_RELEASE`), so typing one letter adds two actions.
   - A mouse click is recorded as **one action** (`MOUSE_CLICK`, with the button and screen position). Press and release aren't separated.
   - Each scroll-wheel movement is also one action (`MOUSE_SCROLL`).
2. **Learn:** on every input, `SequenceLearner` checks the recent actions for possible sequences (36 to 80 actions long, which is about 18 to 40 keystrokes). New sequences are saved, and repeats increase the sequence's occurrence count.
3. **Store:** `SequenceStore` saves sequences and their statistics in a local SQLite database (`automation.db`). It's the only class that runs SQL. A sequence becomes **active**, meaning it can be suggested, once it has occurred at least twice.
4. **Detect:** `PatternDetector` compares what you're doing now against active sequences and finds those whose first 12 actions match.
5. **Suggest:** `SuggestionEngine` picks the best match, using its length and your past approvals and dismissals.
6. **Approve:** `NotifPopup` shows the suggestion. Recording pauses while it's open.
7. **Replay:** if you approve, `ReplayEngine` performs the remaining actions with their recorded timing.

`Controller` connects these steps, and `Main` starts the app.

## Settings

While the app runs, it sits in the system tray. Recording is on by default. Open **Settings** from the tray icon menu to turn recording on or off and adjust other options. To open settings at startup instead, run the app with `--settings`.

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 17 |
| UI | JavaFX 21 (settings page), Swing/AWT (popups, tray icon) |
| Input capture | JNativeHook 2.2.2, JNA 5.15 (active window) |
| Replay | Java `Robot` |
| Storage | SQLite ([sqlite-jdbc-crypt fork 3.53.4](https://github.com/Willena/sqlite-jdbc-crypt)) |
| Build | Maven (shade plugin for a runnable JAR) |
| Testing | JUnit 5 |

## Getting started

**Requirements:** Windows 10 or 11, (For Development: JDK 17-25 and Maven).

To install the packaged app, see the [installation guide](INSTALL.md). To build from source:

```bash
git clone https://github.com/UNO-CSCI4830/KeyboardMouseRecognition.git
cd KeyboardMouseRecognition
mvn package
java -jar target/keyboard-mouse-recognition-0.1.jar
```

Or run it straight from the source with the included scripts, which use `mvn clean compile exec:java`: `test.ps1` (PowerShell) on Windows, `test.sh` on Linux/macOS.

To run the unit tests:

```bash
mvn test
```

**Note:** if you pull a version with database changes, delete `automation.db` in the project folder before running. It's recreated on startup, and it's excluded from git.

## Project structure

```
pom.xml            Maven build and dependencies
test.ps1, test.sh  Scripts to compile and run the app with Maven
src/               Application source code
  Main.java              Starts the app and wires the components together
  Controller.java        Runs the record → learn → detect → suggest → replay flow
  InputTracker.java      Captures keyboard and mouse input
  Action.java            One keyboard or mouse action
  ActionType.java        Types of actions
  Sequence.java          An ordered list of actions
  SequenceLearner.java   Finds repeated sequences in the input stream
  SequenceStore.java     SQLite storage for sequences and statistics
  SequenceStats.java     Occurrence, approval and dismissal counts
  PatternDetector.java   Matches current input against active sequences
  SuggestionEngine.java  Picks the best sequence to suggest
  NotifPopup.java        Approve/dismiss popup
  SettingsPage.java      Settings window
  TrayMenu.java          System tray icon and menu
  PasswordPopup.java     Password prompt dialog
  ReplayEngine.java      Replays the remaining actions
  schema.sql             Database tables
  main/resources/        Tray icon image
test/              JUnit tests
```

## Documentation

- [Software Requirements Specification (SRS)](SRS.pdf): functional and non-functional requirements
- [Wiki](https://github.com/UNO-CSCI4830/KeyboardMouseRecognition/wiki): team members and contributions, and how we used generative AI
- [Sprint Plans & Retrospectives](https://github.com/UNO-CSCI4830/KeyboardMouseRecognition/wiki/Sprint-Plans-&-Retrospectives)
- [Scrum Meetings](https://github.com/UNO-CSCI4830/KeyboardMouseRecognition/wiki/Scrum-Meetings)
- [Product Backlog](https://github.com/UNO-CSCI4830/KeyboardMouseRecognition/wiki/Product-Backlogs): requirement status and pull request links
- [Bug Management](https://github.com/UNO-CSCI4830/KeyboardMouseRecognition/wiki/Bug-Management): known bugs and how they were resolved

## Team

| Member | GitHub | Role |
|---|---|---|
| Colin Correz | [Colphon](https://github.com/Colphon) | Team Leader, Software Developer |
| Nick Nielsen | [Wevday1](https://github.com/Wevday1) | Architect, Scribe |
| Ginnie Walton | [GWalton2004](https://github.com/GWalton2004) | Software Developer, Quality Assurance |
| Tyrone Johnson | [tyronemjohnsonii](https://github.com/tyronemjohnsonii) | Software Developer |
| Madeline Krause | [MaddieMewmews](https://github.com/MaddieMewmews) | Tech Support, Quality Assurance |
| Marvin Bakar | [m-bakar-0](https://github.com/m-bakar-0) | Scribe, Software Developer |

## Attributions
* **Logo:** "[Robot arm icon](https://commons.wikimedia.org/wiki/File:Robot_arm_icon.svg)" by [Danilo.mac](https://commons.wikimedia.org/wiki/User:Danilo.mac), licensed under [CC BY-SA 4.0](https://creativecommons.org).
