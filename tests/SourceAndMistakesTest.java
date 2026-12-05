import com.gladbox.driftscroll.SourceText;
import com.gladbox.driftscroll.TypingMistakes;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Random;

public class SourceAndMistakesTest {
    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }
    private static String read(byte[] bytes) throws IOException { return SourceText.read(new ByteArrayInputStream(bytes)); }
    private static void rejected(byte[] bytes) throws IOException {
        boolean rejected = false;
        try { read(bytes); } catch (IOException | IllegalArgumentException expected) { rejected = true; }
        check(rejected, "Invalid file accepted");
    }
    public static void main(String[] args) throws Exception {
        for (String sample : new String[] {
                "print('hello')\n", "class Main {\n\tint x = 1;\n}", "#include <stdio.h>\nint main() { return 0; }\n",
                "const message = 'café ☕ 😀';\n", "target:\n\techo done\n"}) {
            check(read(sample.getBytes(StandardCharsets.UTF_8)).equals(sample), "Source or tabs changed");
            check(read(("\ufeff" + sample).getBytes(StandardCharsets.UTF_8)).equals(sample), "UTF-8 BOM failed");
            check(read(("\ufeff" + sample).getBytes(StandardCharsets.UTF_16LE)).equals(sample), "UTF-16 LE failed");
            check(read(("\ufeff" + sample).getBytes(StandardCharsets.UTF_16BE)).equals(sample), "UTF-16 BE failed");
            check(read(sample.getBytes(StandardCharsets.UTF_16LE)).equals(sample), "BOM-less UTF-16 LE failed");
            check(read(sample.getBytes(StandardCharsets.UTF_16BE)).equals(sample), "BOM-less UTF-16 BE failed");
        }
        check(read("a\r\nb\rc\n".getBytes(StandardCharsets.UTF_8)).equals("a\nb\nc\n"), "Newline normalization");
        String damaged = "# line\r\n".repeat(481) + "\tprint('hel\u0015lo')\r\n";
        SourceText.ImportResult cleaned = SourceText.readForImport(new ByteArrayInputStream(damaged.getBytes(StandardCharsets.UTF_8)));
        check(cleaned.removed() == 1, "Control count");
        check(cleaned.text().equals(damaged.replace("\u0015", "").replace("\r\n", "\n")), "Cleanup changed other source characters");
        check(SourceText.normalize(cleaned.text()).equals(cleaned.text()), "Cleaned Flow input rejected at session start");
        String legacyControl = "# cafe\u00e9\r\n\tprint('hello')\u0015\r\n";
        SourceText.ImportResult legacyCleaned = SourceText.readForImport(new ByteArrayInputStream(legacyControl.getBytes(java.nio.charset.Charset.forName("windows-1252"))));
        check(legacyCleaned.removed() == 1 && legacyCleaned.guessed(), "Legacy cleanup metadata");
        check(legacyCleaned.text().equals(legacyControl.replace("\u0015", "").replace("\r\n", "\n")), "Legacy cleanup altered printable text or whitespace");
        for (String binary : new String[] {"text\0data", "a\u0001\u0002\u0003b"}) {
            boolean failed = false;
            try { SourceText.readForImport(new ByteArrayInputStream(binary.getBytes(StandardCharsets.UTF_8))); }
            catch (IOException | IllegalArgumentException expected) { failed = true; }
            check(failed, "Cleanup accepted binary data");
        }
        check(SourceText.fromLine("a\nb\nc\n", 2).equals("b\nc\n"), "Start line");
        check(SourceText.lines("a\nb\n") == 2 && SourceText.lines("a\nb") == 2, "Line count");
        for (int line : new int[] {0, -1, 4}) {
            boolean failed = false;
            try { SourceText.fromLine("a\nb\nc\n", line); } catch (IllegalArgumentException e) { failed = true; }
            check(failed, "Invalid start line accepted");
        }
        rejected(new byte[0]); rejected(new byte[] {0, 1, 2});
        String legacy = "print('caf\u00e9') # \u201cquotes\u201d \u20ac\n";
        SourceText.ImportResult imported = SourceText.readForImport(new ByteArrayInputStream(legacy.getBytes(java.nio.charset.Charset.forName("windows-1252"))));
        check(imported.text().equals(legacy) && imported.guessed() && imported.removed() == 0, "Legacy text fallback changed characters");
        check(read("caf\u00e9".getBytes(StandardCharsets.ISO_8859_1)).equals("caf\u00e9"), "Latin-1 printable text");
        rejected(new byte[] {(byte)0xef, (byte)0xbb, (byte)0xbf, (byte)0xc3, 0x28});
        rejected(new byte[] {(byte)0x81});
        rejected(new byte[] {(byte) 0xff, (byte) 0xfe, 65});
        rejected(new byte[] {65, 0, 66, 0, 67});
        rejected(new byte[] {65, 0, 1, 0, 66, 0});
        for (int size : new int[] {256 * 1024, 256 * 1024 + 1, 2 * 1024 * 1024}) {
            byte[] large = new byte[size]; java.util.Arrays.fill(large, (byte) 'x');
            check(read(large).length() == size, "File above former size limit was truncated or rejected");
        }
        TypingMistakes mistakes = new TypingMistakes(new Random(42));
        String source = "class Main {\n    int result = calculateValue(123);\n}\n".repeat(2000);
        StringBuilder editor = new StringBuilder();
        int count = 0, last = -1000;
        for (int i = 0; i < source.length(); i++) {
            char intended = source.charAt(i), wrong = mistakes.replacement(intended);
            if (wrong != 0) {
                check(Character.isLetter(intended) && wrong != intended, "Wrong substitution");
                check(Character.isUpperCase(intended) == Character.isUpperCase(wrong), "Case changed");
                check(i - last > 30, "Too many mistakes in a row"); last = i;
                int before = editor.length();
                editor.append(wrong);
                editor.deleteCharAt(editor.length() - 1); // Backspace: must only remove the injected letter.
                check(editor.length() == before, "Recovery removed source text");
                check(mistakes.noticeDelay() >= 250 && mistakes.noticeDelay() <= 750, "Notice timing");
                check(mistakes.retypeDelay() >= 80 && mistakes.retypeDelay() <= 260, "Recovery timing");
                count++;
            }
            editor.append(intended);
        }
        check(count > 100, "No meaningful correction coverage");
        check(editor.toString().equals(source), "Recovered output differs from source");
        System.out.println("PASS: Python/Java/C/JS/text import, UTF-8/16 BOMs, Unicode, tabs, newlines, start-line bounds, invalid/binary/large files, and " + count + " simulated typo recoveries with exact final output.");
    }
}
