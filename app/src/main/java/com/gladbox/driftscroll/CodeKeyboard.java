package com.gladbox.driftscroll;

import android.content.*;
import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.os.*;
import android.app.KeyguardManager;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Locale;

/** A user-selected IME, sending only prepared text to spacedesk's input connection. */
public class CodeKeyboard extends InputMethodService {
    public static final String TARGET = "ph.spacedesk.beta";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final KeyCharacterMap keyMap = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);
    private TextView status;
    private Button start, pause;
    private boolean active, paused, inputReady;
    private long deadline, pausedAt, dueAt;
    private int position, line, cycle;
    private String message = "Open spacedesk and activate its keyboard input.";
    private Config config;
    private TypingRhythm rhythm;
    private TypingMistakes mistakes;
    private boolean wrongPending, correctNext;
    private InputConnection correctionConnection;
    private boolean cleanIndent;
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { stop("Stopped: screen locked"); }
    };

    public record Config(String code, int minutes, int lineSeconds, int charMillis, boolean repeat, boolean indent, boolean commit, boolean varied, boolean mistakes, int startLine) { }
    public static Config readSettings(SharedPreferences prefs) {
        try {
            int minutes = Integer.parseInt(prefs.getString("minutes", "10"));
            int lineSeconds = Integer.parseInt(prefs.getString("lineSeconds", "2"));
            int charMillis = Integer.parseInt(prefs.getString("charMillis", "80"));
            if (minutes < 0 || lineSeconds < 0 || charMillis < 20)
                throw new IllegalArgumentException("Use 0 or more minutes/line seconds, and at least 20 milliseconds per character.");
            int startLine = Integer.parseInt(prefs.getString("startLine", "1"));
            boolean commit = prefs.getBoolean("commit", false);
            String code = SourceText.fromLine(SourceText.normalize(prefs.getString("code", CodeSamples.CODE[0])), startLine);
            if (!commit) for (int i = 0; i < code.length(); i++) if (code.charAt(i) > 126)
                throw new IllegalArgumentException("This file contains Unicode. Enable direct-text compatibility mode and test your remote editor first.");
            return new Config(code, minutes, lineSeconds, charMillis,
                    prefs.getBoolean("repeat", false), prefs.getBoolean("indent", true), commit, prefs.getBoolean("varied", true), prefs.getBoolean("mistakes", false), startLine);
        } catch (NumberFormatException e) { throw new IllegalArgumentException("Enter whole numbers for all timing fields."); }
    }
    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() {
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(8), dp(12), dp(12)); panel.setBackgroundColor(Color.rgb(235, 243, 237));
        status = new TextView(this); status.setTextColor(Color.rgb(30, 49, 42)); status.setTextSize(15); panel.addView(status);
        LinearLayout controls = new LinearLayout(this); panel.addView(controls);
        start = button(controls, "Start", this::begin);
        pause = button(controls, "Pause", this::togglePause);
        button(controls, "Stop", () -> stop("Stopped by you"));
        button(controls, "Keyboard", () -> { stop("Stopped: keyboard switch"); ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(); });
        Button settings = new Button(this); settings.setText("Code & timing settings"); settings.setAllCaps(false);
        settings.setOnClickListener(view -> { stop("Stopped: settings opened"); startActivity(new Intent(this, TypingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
        panel.addView(settings); updatePanel(); return panel;
    }
    private Button button(LinearLayout row, String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setTextSize(13); b.setAllCaps(false); b.setOnClickListener(v -> action.run());
        row.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1)); return b;
    }
    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        inputReady = false; // Never send a pending correction into a newly focused input.
        super.onStartInput(info, restarting);
        stop("Input changed. Press Start only when the PC editor is focused.");
        inputReady = info != null && TARGET.equals(info.packageName);
        updatePanel();
    }
    @Override public void onFinishInput() { inputReady = false; stop("Input closed"); super.onFinishInput(); }
    @Override public void onFinishInputView(boolean finishingInput) { stop("Stopped: typing panel closed"); super.onFinishInputView(finishingInput); }
    @Override public void onDestroy() { stop("Keyboard disconnected"); unregisterReceiver(screenOff); super.onDestroy(); }

    private boolean connected() {
        EditorInfo editor = getCurrentInputEditorInfo();
        return inputReady && editor != null && TARGET.equals(editor.packageName) && getCurrentInputConnection() != null
                && ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()
                && !((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked();
    }
    private void begin() {
        if (active) return;
        if (!connected()) { stop("Activate spacedesk's keyboard input first."); return; }
        try { config = readSettings(getSharedPreferences("typing", MODE_PRIVATE)); }
        catch (IllegalArgumentException e) { stop(e.getMessage()); return; }
        if (ScrollService.instance != null) ScrollService.instance.stopSession("Switched to code typing");
        active = true; paused = false; cleanIndent = false; position = 0; line = config.startLine; cycle = 1;
        wrongPending = false; correctNext = false; correctionConnection = null;
        mistakes = new TypingMistakes(new java.util.Random());
        rhythm = new TypingRhythm(config.code, config.charMillis, config.lineSeconds, config.varied, new java.util.Random());
        deadline = config.minutes == 0 ? 0 : SystemClock.elapsedRealtime() + config.minutes * 60000L;
        dueAt = SystemClock.elapsedRealtime() + 1500;
        message = "Starting in 1.5 seconds • keep the PC editor focused";
        handler.post(heartbeat); handler.postDelayed(typeNext, 1500); updatePanel();
    }
    private void togglePause() {
        if (!active) return;
        long now = SystemClock.elapsedRealtime();
        if (paused) {
            if (!connected()) { stop("Input disconnected. Check the editor before restarting."); return; }
            long duration = now - pausedAt;
            if (deadline != 0) deadline += duration;
            dueAt += duration;
            paused = false;
            handler.postDelayed(typeNext, Math.max(1, dueAt - now));
        } else {
            if (!recoverPending()) { stop("Correction interrupted; check the final character in your editor."); return; }
            pausedAt = now; paused = true; handler.removeCallbacks(typeNext);
        }
        updatePanel();
    }
    private final Runnable heartbeat = new Runnable() {
        @Override public void run() {
            if (!active) return;
            if (!connected()) { stop("Stopped: spacedesk input disconnected"); return; }
            if (expired()) { stop("Session timer complete"); return; }
            updatePanel(); handler.postDelayed(this, 200);
        }
    };
    private boolean expired() { return deadline != 0 && (paused ? pausedAt : SystemClock.elapsedRealtime()) >= deadline; }
    private final Runnable typeNext = new Runnable() {
        @Override public void run() {
            if (!active || paused) return;
            if (!connected()) { stop("Stopped: spacedesk input disconnected"); return; }
            if (expired()) { stop("Session timer complete"); return; }
            try {
                InputConnection connection = getCurrentInputConnection();
                if (wrongPending) {
                    if (!recoverPending()) { stop("Correction interrupted; check the final character in your editor."); return; }
                    schedule(mistakes.retypeDelay());
                    return;
                }
                if (cleanIndent) {
                    // Only after our own Enter: clear the fresh line's automatically inserted indentation.
                    if (!chord(connection, KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_SHIFT_ON) || !key(connection, KeyEvent.KEYCODE_FORWARD_DEL, 0)) {
                        stop("Input rejected; inspect the last line before restarting."); return;
                    }
                    cleanIndent = false;
                }
                char c = config.code.charAt(position);
                if (config.mistakes && !correctNext) {
                    char wrong = mistakes.replacement(c);
                    if (wrong != 0) {
                        if (!sendCharacter(connection, String.valueOf(wrong))) { stop("Input rejected; inspect the last character."); return; }
                        wrongPending = true; correctionConnection = connection;
                        schedule(mistakes.noticeDelay());
                        return;
                    }
                }
                boolean sent;
                int width = Character.charCount(config.code.codePointAt(position));
                if (c == '\n') {
                    sent = key(connection, KeyEvent.KEYCODE_ESCAPE, 0) && key(connection, KeyEvent.KEYCODE_ENTER, 0);
                } else if (c == '\t') {
                    sent = config.commit ? connection.commitText("\t", 1) : key(connection, KeyEvent.KEYCODE_TAB, 0);
                } else {
                    sent = sendCharacter(connection, config.code.substring(position, position + width));
                }
                if (!sent) { stop("spacedesk rejected input. Try the compatibility option in settings."); return; }
                long wait = rhythm.delayAfter(position);
                correctNext = false;
                position += width;
                if (c == '\n') { line++; cleanIndent = config.indent; }
                if (position == config.code.length()) {
                    if (!config.repeat) { stop("Code sent • check the result in PyCharm"); return; }
                    // Separate copies even when the selected file has no trailing newline.
                    if (c != '\n' && !(key(connection, KeyEvent.KEYCODE_ESCAPE, 0) && key(connection, KeyEvent.KEYCODE_ENTER, 0))) {
                        stop("Input rejected at repeat boundary"); return;
                    }
                    cleanIndent = config.indent;
                    position = 0; line = config.startLine; cycle++;
                }
                message = "Typing";
                schedule(wait);
            } catch (RuntimeException e) { stop("Input failed. Check the editor before restarting."); }
        }
    };
    private void schedule(long wait) {
        dueAt = SystemClock.elapsedRealtime() + wait;
        handler.postDelayed(typeNext, wait);
    }
    private boolean sendCharacter(InputConnection connection, String text) {
        if (config.commit) return connection.commitText(text, 1);
        KeyEvent[] events = keyMap.getEvents(text.toCharArray());
        if (events == null) return false;
        for (KeyEvent event : events) if (!connection.sendKeyEvent(event)) return false;
        return true;
    }
    private boolean recoverPending() {
        if (!wrongPending) return true;
        boolean recovered = false;
        try {
            if (connected() && getCurrentInputConnection() == correctionConnection)
                recovered = key(correctionConnection, KeyEvent.KEYCODE_DEL, 0);
        } catch (RuntimeException ignored) { }
        // Do not retry a failed deletion: its delivery may be uncertain.
        wrongPending = false; correctionConnection = null; correctNext = true;
        return recovered;
    }
    private boolean key(InputConnection connection, int code, int meta) {
        long now = SystemClock.uptimeMillis();
        boolean down = connection.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD, android.view.InputDevice.SOURCE_KEYBOARD));
        boolean up = connection.sendKeyEvent(new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD, android.view.InputDevice.SOURCE_KEYBOARD));
        return down && up;
    }
    private boolean chord(InputConnection c, int code, int meta) {
        long now = SystemClock.uptimeMillis();
        boolean down = c.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, meta));
        boolean body = down && key(c, code, meta);
        boolean up = c.sendKeyEvent(new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, 0));
        return body && up;
    }
    private void stop(String reason) {
        if (!recoverPending()) reason += " • correction interrupted; check the final character";
        active = false; paused = false; handler.removeCallbacksAndMessages(null); message = reason; updatePanel();
    }
    private void updatePanel() {
        if (status == null) return;
        String text = message;
        if (active) {
            long left = deadline == 0 ? -1 : Math.max(0, (deadline - (paused ? pausedAt : SystemClock.elapsedRealtime()) + 999) / 1000);
            text = (paused ? "Paused" : wrongPending || correctNext ? "Correcting" : "Typing") + " • line " + line + " • copy " + cycle + " • "
                    + (left < 0 ? "no time limit" : String.format(Locale.getDefault(), "%d:%02d left", left / 60, left % 60));
        } else if (!inputReady) text = message + " • activate keyboard input inside spacedesk. Use Keyboard for normal typing.";
        status.setText(text); start.setEnabled(!active && inputReady); pause.setEnabled(active); pause.setText(paused ? "Resume" : "Pause");
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
