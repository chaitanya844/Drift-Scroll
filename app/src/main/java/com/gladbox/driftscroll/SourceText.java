package com.gladbox.driftscroll;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;

/** Reads a selected text file, never executes it. */
public final class SourceText {
    private SourceText() { }
    public static String read(InputStream input) throws IOException {
        return normalize(decode(input));
    }
    public record ImportResult(String text, int removed) { }
    public static ImportResult readForImport(InputStream input) throws IOException {
        String text = decode(input);
        int controls = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 0) throw new IOException("The file contains NUL characters. Save it as plain UTF-8 text before importing.");
            if (unsupported(c) && c != '\r') controls++;
        }
        if (controls > Math.max(2, text.length() / 100))
            throw new IOException("Too many control characters for a source file. Save it as plain UTF-8 text before importing.");
        if (controls == 0) return new ImportResult(normalize(text), 0);
        StringBuilder cleaned = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!unsupported(c) || c == '\r') cleaned.append(c);
        }
        return new ImportResult(normalize(cleaned.toString()), controls);
    }
    private static boolean unsupported(char c) {
        return (c < 32 && c != '\n' && c != '\t') || c == 127;
    }
    private static String decode(InputStream input) throws IOException {
        if (input == null) throw new IOException("This file provider could not open the file.");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
        }
        byte[] bytes = output.toByteArray();
        Charset charset = StandardCharsets.UTF_8;
        int offset = 0;
        if (bytes.length >= 3 && bytes[0] == (byte) 0xef && bytes[1] == (byte) 0xbb && bytes[2] == (byte) 0xbf) offset = 3;
        else if (bytes.length >= 2 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xfe) { charset = StandardCharsets.UTF_16LE; offset = 2; }
        else if (bytes.length >= 2 && bytes[0] == (byte) 0xfe && bytes[1] == (byte) 0xff) { charset = StandardCharsets.UTF_16BE; offset = 2; }
        else {
            // Some editors save UTF-16 without a BOM. Decoding those bytes as UTF-8
            // would leave NULs between letters and incorrectly report a binary file.
            int pairs = Math.min(bytes.length / 2, 4096);
            int evenZeros = 0, oddZeros = 0;
            for (int i = 0; i < pairs; i++) {
                if (bytes[2 * i] == 0) evenZeros++;
                if (bytes[2 * i + 1] == 0) oddZeros++;
            }
            if (pairs >= 2) {
                if (oddZeros > pairs * 0.6 && evenZeros < pairs * 0.1) charset = StandardCharsets.UTF_16LE;
                else if (evenZeros > pairs * 0.6 && oddZeros < pairs * 0.1) charset = StandardCharsets.UTF_16BE;
            }
        }
        try {
            String text = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset)).toString();
            return text;
        } catch (CharacterCodingException e) { throw new IOException("The file's text encoding could not be read. Save it as UTF-8 in your editor and select it again."); }
    }
    public static String normalize(String text) {
        if (text.startsWith("\ufeff")) text = text.substring(1);
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        if (text.trim().isEmpty()) throw new IllegalArgumentException("The selected code is empty.");
        int line = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (unsupported(c))
                throw new IllegalArgumentException(String.format(java.util.Locale.ROOT,
                        "Unsupported control character U+%04X on line %d. Save the source as UTF-8 text in your editor and select it again.", (int) c, line));
            if (c == '\n') line++;
        }
        return text;
    }
    public static int lines(String text) {
        int result = 1;
        for (int i = 0; i < text.length() - 1; i++) if (text.charAt(i) == '\n') result++;
        return result;
    }
    public static String fromLine(String text, int line) {
        if (line < 1 || line > lines(text)) throw new IllegalArgumentException("Start line must be between 1 and " + lines(text) + ".");
        int offset = 0;
        for (int i = 1; i < line; i++) offset = text.indexOf('\n', offset) + 1;
        return text.substring(offset);
    }
}
