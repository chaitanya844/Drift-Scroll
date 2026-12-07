package com.gladbox.driftscroll;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class TypingActivity extends Activity {
    @Override protected void onResume(){super.onResume();DriftTheme.refresh(this);}
    private SharedPreferences prefs;
    private EditText preview;
    private EditText startLine;
    private TextView sourceLabel;
    private Spinner samples;
    private int importGeneration;
    private int selected;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); getSharedPreferences("typing",MODE_PRIVATE).edit().putBoolean("flowMode",false).apply();
        getSharedPreferences("typing", MODE_PRIVATE).edit().putBoolean("excelMode", false).apply();
        prefs = getSharedPreferences("typing", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(20), dp(22), dp(24));
        scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(scroll); DriftTheme.header(this,root);
        text(root, "Code typing · spacedesk", 26);
        text(root, "Choose a source file or a sample. Then connect spacedesk, focus an empty file in your PC editor, activate spacedesk's keyboard input and select Drift Code Typing. Press Start in its typing panel.", 15);
        text(root, "Only spacedesk receives typing. The panel cannot see which Windows app is focused, so keep the caret in your editor. Code is inserted, never run.", 14);
        button(root, "Open text file (.txt)", () -> openFile("text/plain"));
        button(root, "Open any source file (.py, .java, .c, .txt, …)", () -> openFile("*/*"));
        sourceLabel = new TextView(this); sourceLabel.setTextSize(14); root.addView(sourceLabel);
        text(root, "Any plain-text source extension · Automatic UTF-8/UTF-16 detection, plus Windows-1252 / Western ANSI fallback. Review legacy text before typing. No fixed file-size cap; large files depend on available device memory. Imported text is copied into the preview; the original file stays untouched.", 13);
        samples = new Spinner(this);
        samples.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, CodeSamples.NAMES));
        selected = Math.max(0, Math.min(CodeSamples.NAMES.length - 1, prefs.getInt("sample", 0)));
        samples.setSelection(selected);
        root.addView(samples);
        text(root, "Preview / edit code", 16);
        preview = new EditText(this);
        preview.setTypeface(Typeface.MONOSPACE);
        preview.setTextSize(15);
        preview.setGravity(android.view.Gravity.TOP);
        preview.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        preview.setText(prefs.getString("code", CodeSamples.CODE[selected]));
        root.addView(preview, new LinearLayout.LayoutParams(-1, dp(220)));
        saveText(preview, "code");
        refreshSource();
        samples.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == selected) return;
                selected = position;
                prefs.edit().putInt("sample", position).remove("sourceName").putString("startLine", "1").apply();
                if (startLine != null) startLine.setText("1");
                preview.setText(position == CodeSamples.NAMES.length - 1 ? prefs.getString("custom", CodeSamples.CODE[position]) : CodeSamples.CODE[position]);
                refreshSource();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        startLine = number(root, "Start from line · first line = 1", "startLine", "1");
        number(root, "Session minutes · 0 = unlimited", "minutes", "10");
        check(root, "Sleep hotkey after timer / scheduled stop (PC shortcut required)", "sleepHotkeyEnabled", false);
        text(root, "Requires the verified Ctrl+Alt+F9 Windows shortcut. Shows a 10-second Cancel countdown. Test in PC Test mode first; do not test after arming Sleep. No command text is sent. The final hotkey is an exception to scheduled stop.", 13);
        number(root, "Base pause between lines · seconds", "lineSeconds", "2");
        number(root, "Base time between characters · milliseconds", "charMillis", "80");
        check(root, "Varied rhythm · bursts and pauses around code blocks", "varied", true);
        text(root, "Varied rhythm includes reading pauses before lines, longer pauses for complex blocks, gradual pacing, and occasional checking pauses. Switch it off for fixed timing. The session timer includes these pauses.", 14);
        check(root, "Occasional typos + Backspace recovery", "mistakes", false);
        text(root, "Only letters are mistyped, then corrected before continuing. Pause/Stop attempts to remove an outstanding typo. If the connection drops, check the final character. Disable editor autocomplete for reliable recovery.", 13);
        check(root, "Repeat the code until the timer ends or I stop", "repeat", false);
        check(root, "Clear automatic indentation on each new line (editor dependent)", "indent", true);
        check(root, "Prefer direct text (automatic for Unicode)", "commit", false);
        text(root, "For PyCharm: start on an empty line, use an English keyboard layout, and turn off automatic completion / paired quotes and brackets if they interfere. Repeating appends another copy. Timing includes both typing and line pauses.", 14);
        button(root, "Enable Drift typing keyboard", () -> new AlertDialog.Builder(this)
                .setTitle("Enable the typing panel")
                .setMessage("Android treats this as a keyboard. Drift only sends the code you prepared to spacedesk; it does not read existing editor text or send data online. Enable Drift Code Typing on the next screen. You can switch back to your normal keyboard anytime.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))).show());
        button(root, "Choose keyboard", () -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        button(root, "Check settings and open spacedesk", () -> {
            try {
                CodeKeyboard.readSettings(prefs);
                if (ScrollService.instance != null) ScrollService.instance.stopSession("Switched to code typing");
                Intent launch = getPackageManager().getLaunchIntentForPackage(CodeKeyboard.TARGET);
                if (launch == null) throw new IllegalArgumentException("Install spacedesk on this device first.");
                startActivity(launch);
            } catch (IllegalArgumentException error) {
                new AlertDialog.Builder(this).setMessage(error.getMessage()).setPositiveButton("OK", null).show();
            }
        });
        root.setFocusableInTouchMode(true);
        root.requestFocus();
    }
    private void openFile(String mimeType) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(mimeType);
        try { startActivityForResult(picker, 41); }
        catch (android.content.ActivityNotFoundException error) { showError("No file picker is available on this device."); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 41 || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        int token = ++importGeneration;
        sourceLabel.setText("Reading selected file…");
        new Thread(() -> {
            try {
                String name = "Imported source";
                try (Cursor cursor = getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) name = cursor.getString(0);
                }
                final SourceText.ImportResult imported;
                try (java.io.InputStream input = getContentResolver().openInputStream(uri)) { imported = SourceText.readForImport(input); }
                final String filename = name + (ImportCompatibility.needsDirectText(imported.text()) ? " (Unicode direct text automatic)" : "") + " · " + imported.encoding() + (imported.guessed() ? " (assumed; review preview)" : "");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || token != importGeneration) return;
                    refreshSource();
                    if (imported.removed() > 0) {
                        new AlertDialog.Builder(this).setTitle("Remove invisible control characters?")
                                .setMessage("Found " + imported.removed() + " unsupported control character(s). Remove them from the imported copy? The original file stays unchanged. Review the preview before typing; removing characters may affect code.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Remove and import", (dialog, which) -> {
                                    if (!isFinishing() && !isDestroyed() && token == importGeneration)
                                        applyImport(filename, imported.text());
                                }).show();
                    } else applyImport(filename, imported.text());
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || token != importGeneration) return;
                    refreshSource();
                    showError(error.getMessage() == null ? "Could not read this source file." : error.getMessage());
                });
            }
        }, "source-file-reader").start();
    }
    private void applyImport(String filename, String content) {
                    selected = CodeSamples.NAMES.length - 1;
                    prefs.edit().putInt("sample", selected).putString("sourceName", filename).putString("custom", content)
                            .putString("code", content).putString("startLine", "1").apply();
                    samples.setSelection(selected);
                    preview.setText(content);
                    preview.setSelection(0);
                    startLine.setText("1");
                    refreshSource();
    }
    private void refreshSource() {
        if (preview != null) sourceLabel.setText(prefs.getString("sourceName", "Sample / custom code") + " · " + SourceText.lines(preview.getText().toString()) + " lines");
    }
    private void showError(String message) { new AlertDialog.Builder(this).setTitle("Code typing").setMessage(message).setPositiveButton("OK", null).show(); }
    private void saveText(EditText field, String key) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                SharedPreferences.Editor edit = prefs.edit().putString(key, s.toString());
                if (key.equals("code") && selected == CodeSamples.NAMES.length - 1) edit.putString("custom", s.toString());
                edit.apply();
                if (key.equals("code")) refreshSource();
            }
            public void afterTextChanged(Editable e) { }
        });
    }
    private EditText number(LinearLayout root, String label, String key, String fallback) {
        text(root, label, 15);
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setSingleLine(true);
        field.setSelectAllOnFocus(true);
        field.setText(prefs.getString(key, fallback));
        field.setContentDescription(label);
        root.addView(field);
        saveText(field, key);
        return field;
    }
    private void check(LinearLayout root, String label, String key, boolean fallback) {
        CheckBox box = new CheckBox(this); box.setText(label); box.setChecked(prefs.getBoolean(key, fallback));
        box.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean(key, checked).apply()); root.addView(box);
    }
    private void text(LinearLayout root, String value, int size) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(Color.rgb(30, 49, 42));
        view.setPadding(0, dp(8), 0, dp(8)); root.addView(view);
    }
    private void button(LinearLayout root, String title, Runnable action) {
        Button view = new Button(this); view.setText(title); view.setAllCaps(false); view.setOnClickListener(v -> action.run()); root.addView(view);
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
