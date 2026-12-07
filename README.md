# Drift Scroll

Current release: **2.5** (versionCode 16). Includes scheduled stop, optional PC sleep via a one-time Windows hotkey shortcut, tracked Alt+Tab switching, improved file compatibility, Flow queues and DOCX typing.

A small native Android app for hands-free PDF reading. Android 8.0 or newer.

[Download the latest APK](https://github.com/chaitanya844/Drift-Scroll/releases/latest) · [Source code](https://github.com/chaitanya844/Drift-Scroll)

- Short upward swipes (24–48 dp, capped at 8% of screen height) scroll the page down. Slow 650–950 ms gestures reduce flicking. Actual page movement depends on the reader, zoom, and touch slop.
- Curved paths with slightly varied horizontal positions; recent rounded endpoints are not reused (the last 8,192 swipes are remembered, keeping memory bounded for unlimited sessions). This is variation for reading comfort, not a guarantee of resembling a person or bypassing detection.
- Random intervals between swipe starts, with no 60-second cap (default 8–18). Positive whole seconds up to the integer input range are accepted.
- Session timer with no 120-minute cap; **0 minutes = unlimited**. Floating Stop shows remaining time or ∞.
- Floating **Pause / Resume** beside Stop freezes both the timer and the wait until the next swipe. Resume continues the same session. Stop works while paused. An already dispatched swipe may finish (under one second) when Pause is tapped.
- Every setting is saved as you edit, even before pressing Start, including unfinished drafts. Existing settings are retained on upgrade. New installations default to unlimited; set an existing installation's duration to 0 to turn off its timer.
- Stops on screen lock, service interruption, failed/cancelled gestures, or opening Android system controls. Sessions do not restart automatically.
- No internet permission, content retrieval, screenshots, analytics, or account required.

## Use

1. Install the debug APK on an Android phone.
2. Open **Drift Scroll**, tap **Enable accessibility**, read the explanation, then enable **Drift Scroll** in Android's settings and return.
3. Set the random delay range and session duration. Tap **Start reading session** and switch to your PDF reader. The timer starts immediately; swipes wait while Drift Scroll is visible.
4. Use a PDF viewer's continuous vertical scrolling mode. The floating **Stop** button ends the session; locking the screen also stops it.

Some Android versions require allowing restricted settings for a sideloaded accessibility app in its App info menu. Enable this only for a build you trust. The accessibility capability is required for gesture injection; the app does not request permission to read window content. A swipe already in progress may finish (under one second) after Stop is pressed. Android scheduling may delay gestures, so configured intervals are not a real-time guarantee.

## Build

### Code typing through spacedesk (1.5)

Open **Code typing for spacedesk** to choose a Python example or edit your own code. Configure session minutes (0 means unlimited), base character timing, base line pause, and optional repetition. Settings save immediately. Enable and select **Drift Code Typing** in Android keyboard settings, then activate spacedesk's keyboard input with an empty PC editor focused. Start, Pause/Resume, Stop, and keyboard switching are available in the typing panel. No PC companion is required. The app inserts code but does not run it, and cannot verify which Windows app has focus.

**Varied rhythm** is on by default. Neighboring characters share changing burst speeds; word boundaries and operators receive small pauses; line pauses vary, with longer gaps around blank lines and indentation decreases. These are simple layout heuristics, not a model of a specific person's typing. Disable the option for fixed timing. All pauses count toward the session timer; manual Pause freezes the timer. Repetition appends another copy rather than replacing previous code.

**Open text file (.txt)** opens a text-file picker. **Open any source file** accepts any plain-text extension, including `.py`, `.java`, `.c`, `.cpp`, `.js`, `.txt`, and `.md`. Android's file picker grants access to only the selected file; no broad storage permission is requested. Version 1.6 removes the fixed file-size cap; practical capacity depends on device memory because the preview is loaded in memory. UTF-8 and UTF-16 with a byte-order mark are supported. Version 1.7 also detects BOM-less UTF-16 source with a strong alternating zero-byte pattern; ambiguous encodings should be saved as UTF-8. Version 1.9 offers **Remove and import** for a small number of unsupported invisible control characters (such as U+0015). Cleanup requires confirmation and only affects the imported copy; review the preview before typing. NUL-containing, control-heavy, empty, or malformed files are rejected without replacing the current preview. Import copies the contents locally and remembers the preview; it does not modify or continuously reread the original. Line endings are normalized, tabs are preserved, and no final newline is added unless separating repeated copies. Unicode source automatically selects direct-text compatibility mode; delivery still depends on the remote client. Review the filename, line count, and preview before starting. **Start from line** types the selected line through the end; repeating repeats that same portion.

**Occasional typos + Backspace recovery** is optional and off by default. It occasionally substitutes an adjacent ASCII letter, waits briefly, sends Backspace, then types the intended character. It does not intentionally mistype punctuation, whitespace, digits, or Unicode. Pause/Stop attempts to remove any outstanding typo on the same input connection; if focus or the connection is lost, no correction is sent into a different input and the status asks you to check the final character. Disable editor autocomplete, snippets and automatic replacements when using recovery; remote delivery cannot guarantee what the PC editor ultimately inserts.

The keyboard only sends to the Android spacedesk package. Use an English keyboard layout, inspect the connection-test sample first, and adjust PyCharm's completion/automatic brackets if needed. The optional indentation cleanup only applies after the app sends Enter, so use a new empty file. Character input can also use the compatibility setting if key events do not work with your spacedesk version.

Timing validation: `./tools/verify-typing.ps1` checks varied and fixed pacing, block pauses, repeated programs, zero line pause, and large timing values. Actual editor behavior depends on spacedesk and PyCharm settings.

Import validation also covers source decoding, tabs/Unicode/newlines, start-line bounds, file size and invalid inputs, and simulated typo/Backspace recovery with exact final text. Device-level file picker and editor behavior are left for user testing.

## Building the Android app

Open this folder in Android Studio with Android SDK 36, Build Tools 36.0.0, and JDK 17 or newer compatible with Gradle 9.1.0. Set `sdk.dir` in `local.properties` to your SDK directory. Run `gradlew.bat assembleDebug lintDebug` on Windows, or `./gradlew assembleDebug lintDebug` elsewhere. APK: `app/build/outputs/apk/debug/app-debug.apk`.

The delivered `DriftScroll-debug.apk` was built with the official SDK command-line tools using `tools/build-apk.ps1`, which compiles resources and Java, generates DEX, aligns the APK, and signs it with a local debug key. This provides a reproducible build without waiting for a full Gradle download. Run `./tools/build-apk.ps1 -SdkRoot /path/to/android-sdk` in PowerShell to rebuild it. This is a locally signed testing build, not a Play Store release.

Validation completed: Java compilation against Android API 36, resource compilation/linking, DEX generation, APK signature verification, and 51,600 generated-gesture checks. Device testing covered the landscape interface, short page movements, timer completion, Pause/Resume, Stop, and settings persistence. Gradle lint, other Android versions, portrait layout, and individual PDF viewers remain unverified.

Pure Java gesture checks can run without the Android SDK:

```powershell
javac -d .tools/test-classes app/src/main/java/com/gladbox/driftscroll/ScrollPlan.java tests/ScrollPlanTest.java
java -cp .tools/test-classes ScrollPlanTest
```

## Device checks

Version 1.2 verification: the floating Pause button changed to Resume; screenshots six seconds apart showed identical reading position and 0:38 remaining. Resume advanced the page and countdown again. Stop while paused removed both controls and ended the session. The user's saved configuration was restored and the temporary reading test app removed.

Version 1.1 verification: 51,600 generated swipes and large-delay overflow checks passed. On the connected device, edited delay and unlimited-duration values persisted through force-stop/relaunch without pressing Start. The original 8–18 second range was restored and duration set to 0. Android disabled accessibility during force-stop; its previous enabled state was restored through Settings.

- Confirm setup, accessibility enable/disable, and settings persistence.
- Start a 1-minute session in a continuous-scroll PDF; check short swipes and timer stop.
- Test floating Stop during a wait and during a swipe; check no later swipe occurs.
- Test screen lock, rotation, service disable, and manual swipe interruption.
- Check portrait/landscape, large font settings, and your PDF viewer at typical zoom.
- Verify minimum/maximum delays and input errors; reopen the app during a session.

API references: [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService), [AGP 9.0](https://developer.android.com/build/releases/agp-9-0-0-release-notes).

## Excel values and scheduled typing (2.3)

Open **Excel values for spacedesk**, import an XLSX workbook, choose a sheet, review the first 20 values, and tap **Use this sheet for typing**. Select only A1 in a blank desktop Excel sheet, outside cell editing mode, before starting the Drift typing panel through spacedesk.

- Imports one sheet's text and numeric values at their original cell addresses. Formula, error, and blank cells are skipped. Formatting, charts, merged-cell recreation, and custom destination offsets are not supported. Dates use stored numbers.
- Uses arrow navigation and Tab to commit values, accounting for Tab's horizontal move. Do not move the selection during typing or Pause. Use an ordinary blank sheet without merged cells, hidden rows/columns, or filtered ranges.
- Supports UTF-8/UTF-16 workbook XML, Unicode values, and multiline cells. Unicode uses direct text delivery; line breaks use Alt+Enter. Actual delivery depends on spacedesk and requires device testing.
- Relaxed pacing defaults to 160 ms per character with varied bursts, 250–650 ms per arrow, 1–3 second cell pauses, an extra 2–5 seconds on row changes, and optional 3–7 second breaks after 5–9 cells. Timing controls save immediately. The preset applies once when upgrading; subsequent custom adjustments are retained.
- Optional letter typos are corrected with Backspace before committing the cell. The app cannot read back or verify desktop Excel contents.
- **Schedule start** in the typing panel supports both code and Excel mode. Pick a device-local time and tap **Arm scheduled start**. A past time means tomorrow. The schedule runs once while the keyboard remains open, spacedesk input is connected, and the device remains unlocked. Stop, closing the keyboard, or locking the device cancels it. The chosen time is remembered, but an armed schedule is not restored after shutdown.

Run ./tools/verify-excel.ps1 for workbook import, navigation, pacing, and scheduled-time checks. These are local logic tests; they do not verify remote Excel delivery. Version 2.4 uses versionCode 15 and includes the navigation fix and scheduled-start update.

## Flow mode and appearance update (2.4)

Flow imports supported code/text files and every nonempty worksheet from XLSX files in the selected folder, in filename order. It previews skipped or unreadable files and freezes copied inputs when prepared. Subfolders are excluded; DOCX body text is supported as described below. Originals are never changed. Each task is entered once; repeating and standalone session duration are overridden. Existing per-mode character timing, pauses, compatibility settings, and optional typo recovery are reused.

Prepare PyCharm and Excel as the two most recent desktop windows. Start in PyCharm if there is code, otherwise Excel. Flow uses Alt+Tab at completed line/cell boundaries after random 10–40 minute active-work blocks. Completed files can advance sooner. Each task retains its in-session position. Additional files/sheets pause for a new blank destination in the current application; tap Destination ready afterward. Flow does not create or save PC files automatically.

After 40–60 minutes of active work, Flow finishes the current line/cell and pauses automatically for 5–8 minutes. It then resumes, with Resume now available. Manual pauses, automatic breaks, and destination setup do not consume work clocks. A due break takes precedence over a timed switch. Scheduled start in the typing panel works with Flow. Screen lock, input disconnection, or Stop ends the session; Stop does not retain progress for restart.

Optional reviews every 3–7 active minutes send a few scroll-up steps followed by the same number down. Code uses Ctrl+Up/Down; Excel brackets arrows with Scroll Lock and requires Scroll Lock initially OFF. Excel reviews are gated until row 100 has been completed; code waits for at least 12 lines. These shortcuts are intended to leave the caret/active cell unchanged; keymaps, viewport boundaries, and remote delivery prevent guaranteeing exact visual restoration. Disable review if your setup does not forward these shortcuts correctly.

The restrained green design now includes lighter sans-serif typography and a saved top-right light/dark toggle. Code previews remain monospace. The typing panel and floating scrolling controls use the selected palette.

Validation: ./tools/verify-flow.ps1 covers clock ranges, review gating, and queue selection; existing Excel, typing and gesture checks remain available. APK compilation/signature verification passed. Light/dark home and Flow settings were inspected on the Lenovo tablet. Unattended switching, break/resume, and review scrolling into PC applications still require device testing; the app cannot verify remote focus or entered content.

## Optional PC sleep at timer expiry

Flow and Excel now expose session minutes (0 = unlimited); Code retains its session timer. Flow counts active time, excluding manual pause, automatic breaks, and destination setup. Its panel displays remaining active session time and precise switch/break countdowns.

Each mode has its own **Sleep PC when timer ends** checkbox, off by default. Timer expiry stops input, attempts pending typo recovery, then shows **PC sleeping in 10 seconds** and **Cancel sleep**. Stop also cancels. A lost connection, locked device, closed keyboard, or failed correction cancels the request. If work finishes early with sleep enabled and a finite timer, the panel remains idle until expiry; otherwise normal completion stops the session.

This optional Windows-only action sends Win+R, a fixed PowerShell command calling System.Windows.Forms.Application.SetSuspendState(Suspend, false, false), and Enter. No imported contents become commands. It depends on spacedesk forwarding Windows shortcuts and an English keyboard layout; Android cannot confirm the Run dialog or actual sleep. The command does not save files. Unlimited sessions never trigger sleep. The feature has not been tested by putting the user's PC to sleep.

API: https://learn.microsoft.com/en-us/dotnet/api/system.windows.forms.application.setsuspendstate

## Context-aware pacing update (2.4)

Varied code typing now pauses before each line based on its length and simple complexity cues; repeated identical lines receive shorter preparation pauses. Excel adds reading time based on cell length, with quicker handling for numeric values. A shared per-task pacing state survives Flow switches and Excel cell changes: the first 80 characters ease in, then later character counts gradually slow the pace. Flow adds mild slowing in the five active minutes before a break. These are timing heuristics, not semantic understanding or real proofreading.

Short checking pauses occur after groups of 4–8 lines/cells. Flow waits 0.9–2.5 seconds before switching and 1.8–4.2 seconds afterward; Pause, Stop, and timer expiry remain active throughout. Review distance varies between 2–7 steps, with matched up/down counts, varied step timing, and a reading pause. Excel reviews still wait until row 100. Code fixed-timing mode bypasses the new line/character timing additions. Actual remote behavior requires device testing.

## Pace controls and practice update (2.4)

The typing panel now has a saved 50–150% typing-speed slider. It adjusts pending and subsequent character/reading delays without changing session countdowns, scheduled starts, automatic break durations, app-switch intervals, review steps, navigation, or sleep countdowns. Correction timing remains unchanged. Fixed code timing still permits this explicit user speed adjustment.

Automatic work patterns distinguish code punctuation, numeric cells, and prose. Repeated structures (same text with different digits) gradually reduce preparation pauses, with a bounded reduction. After automatic breaks or manual pauses of at least 30 seconds, the next 60 characters ease back into the existing rhythm. Per-task pacing survives Flow switching.

**Practice typing pace** on the home screen runs local code, numeric-cell, and text-cell demonstrations using the timing engines. It never sends keyboard events to spacedesk or requests PC sleep. Cell navigation and typo recovery are not simulated. Leaving the practice screen stops its preview. The speed slider preference is shared with real typing.

## Flow session styles (2.4)

Flow settings now include Focused, Relaxed (default), and Careful moods. These adjust typing/reading pace and thinking pauses while retaining the configured speed slider and independent timers. Pace stays correlated within a work section and changes gradually at section boundaries.

Finish-section switching is enabled by default and can be unticked. After the switch timer expires, Flow looks for a completed spreadsheet row or a heuristic code boundary (blank line, dedent, or closing brace). It allows 90 active seconds of grace, then switches at the next completed line/cell; finishing a very long entry can exceed this grace. Final session expiry, Stop, corrections, and manual pause retain priority. This is not a language parser.

After app switches, a settling pause scales with the upcoming value/line. Additional brief thinking pauses occur at safe boundaries. Review distances never repeat back-to-back; intervals vary by mood. Existing long automatic breaks, row-100 Excel review gating, and keyboard-based review remain. Touch review is still a proposed feature, not implemented.

## DOCX tasks in Flow (2.4)

Flow now imports .docx document-body text automatically from the selected folder. Paragraphs, blank paragraphs, explicit line breaks, tabs, Unicode text and table-cell text are extracted. Table layout, formatting, images, headers/footers, list numbering and legacy .doc files are not reproduced. Deleted tracked text is excluded; inserted text is retained. Encrypted or unsupported documents are reported as skipped.

DOCX tasks type into Word using direct-text delivery, existing code timing/typo settings, and no code indentation cleanup. Review scrolling is disabled for Word to avoid caret movement. Each additional document pauses for a new blank Word destination; PC documents are not saved automatically.

Queues containing DOCX require pinned taskbar slots 1 = PyCharm, 2 = Excel, 3 = Word, one window per app. Flow selects these via Win+1/2/3; other queues retain Alt+Tab. Start in PyCharm if code tasks exist, otherwise Word if DOCX tasks exist, otherwise Excel. Re-select and prepare the folder to include newly added DOCX files. The three-app queue rotates without starving Word tasks. Shortcut delivery and Word typing remain dependent on spacedesk and require manual testing.

### File compatibility checks (2.4 update)

Code import checks content before decoding, rejecting Office archives, PDFs, images and RTF even when renamed to .txt. UTF-8/UTF-16 detection, legacy Western fallback and explicit control-character cleanup remain available. Unicode code automatically uses direct-text delivery in standalone and Flow sessions.

Excel and Word validate the actual Office package and explain wrong-task files, damaged archives and unencrypted Save As recovery. Strict OOXML Word bodies and Excel relationship namespaces are supported. Excel validates shared-string references and worksheet address limits before preparing tasks. A failed or superseded Excel import cannot select the previous workbook in the import screen.

Compatibility checks do not convert arbitrary files, repair corrupted source data, validate code syntax, reproduce document formatting, or guarantee delivery to the remote editor. Word imports body text only; Excel imports supported values, skipping formulas and errors. Originals are unchanged. The updated local APK remains version 2.4.

### Alt+Tab-only switching (2.4 update)

This supersedes earlier switching instructions. Flow uses only Alt+Tab; touch targets, reveal gestures, taskbar shortcuts and switching confirmation controls were removed. Prepare the initial Windows order PyCharm, Excel, Word, spacedesk with PyCharm active, one window per app and no extra windows. Keep those windows open even if a task finishes. Reset the order before each new session. Flow groups tasks by code, Excel, Word and tracks the most-recently-used order after every requested switch. The full cycle sends one Tab initially and two subsequently; skipped/completed tasks use recalculated counts. Hold Alt across all Tab presses, then release and settle before typing. New file/sheet destination setup still waits for the user. For partial queues, activate the first participating app from the stated initial order before Start.

Tests cover 300 cycle transitions, skipped tasks and partial queues. Android cannot verify desktop focus or whether spacedesk forwards Alt. Manual switching, extra windows or a dropped shortcut invalidates the tracked order; stop and reset before restarting.

### PC sleep disabled after remote-input failure

Automatic PC sleep is unavailable. The Win+R / Ctrl+A / PowerShell command sequence was removed because spacedesk could forward the command into the active document without opening Run. Saved sleep preferences are ignored and the sleep checkbox is removed from Code, Excel and Flow. Session timers still stop typing; completed tasks stop normally. Use Windows sleep manually until a verified PC-side control channel is implemented. Earlier sleep instructions are obsolete.

### Scheduled stop

Schedule stop at the top of settings applies one shared local-clock deadline to scrolling, code typing, Excel and Flow, including paused sessions, breaks and scheduled starts. Pick 4:00 AM to stop at the next occurrence; the confirmation shows its date. This is a one-time persisted deadline, not a recurring alarm. After expiry, clear or change it before starting again. It stops automation without waiting for a line or file to finish, so inspect the final character if typo recovery was interrupted. It does not sleep the PC. Already dispatched inputs may finish; Android scheduling is not hard real-time. Key releases may still be sent to avoid leaving a modifier held. Other session limits can end work earlier.

### Sleep via one-time Windows shortcut

This supersedes the disabled sleep notice. Run `powershell -File tools/setup-sleep-shortcut.ps1 -Mode Test` once on the PC. It creates a Desktop shortcut bound to Ctrl+Alt+F9 and an on-demand script in LocalAppData/DriftScroll. No companion service, startup process, network listener or typed command is used. Test from the Drift typing panel with Send sleep hotkey: after the 10-second countdown the PC should update `hotkey-test.txt` in that folder. Explorer may take several extra seconds to launch the action. After verifying remote delivery, run the setup script with `-Mode Sleep`. `-Mode Remove` removes the shortcut. The script executes only when the shortcut is invoked.

Enable Sleep hotkey separately in Code, Excel or Flow settings. When the session timer or scheduled-stop deadline expires during an active typing session, all work stops and a cancellable 10-second countdown precedes the final hotkey. This hotkey and necessary key releases are explicit exceptions to scheduled stop. Stop, input closure, lock or disconnect cancel pending sleep. If work ends early with a finite timer/deadline, wait idle until it expires; without a deadline completion simply stops. Scrolling-only sessions do not send this keyboard hotkey. Uncorrected pending typos suppress automatic sleep so the last character can be inspected.

After arming the PC shortcut, Send sleep hotkey is a real sleep action, not a harmless test. The PC script requests Suspend with force=false and wake events enabled. Windows may delay or decline sleep; Android cannot confirm actual sleep. Remote Ctrl+Alt+F9 delivery was verified on the Lenovo/spacedesk setup using the harmless receipt action. Cancellation and real sleep still need user testing. Actual sleep was not invoked during setup. Keep the desktop shortcut in place and avoid assigning the same hotkey to another action.
