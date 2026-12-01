package com.gladbox.driftscroll;

import java.util.Random;

/** Timing only: does not insert, remove or reorder any characters. */
public final class TypingRhythm {
    private final Random random;
    private final String code;
    private final int baseMillis;
    private final long lineMillis;
    private final boolean varied;
    private final byte[] lineKinds;
    private int burstLeft;
    private double pace = 1;

    public TypingRhythm(String code, int baseMillis, int lineSeconds, boolean varied, Random random) {
        if (code == null || baseMillis < 20 || lineSeconds < 0 || random == null)
            throw new IllegalArgumentException("Invalid typing timing settings");
        this.code = code;
        this.baseMillis = baseMillis;
        this.lineMillis = lineSeconds * 1000L;
        this.varied = varied;
        this.random = random;
        lineKinds = new byte[code.length()];
        int start = 0;
        for (int i = 0; i < code.length(); i++) {
            if (code.charAt(i) != '\n') continue;
            String current = code.substring(start, i);
            int nextEnd = code.indexOf('\n', i + 1);
            String next = code.substring(i + 1, nextEnd < 0 ? code.length() : nextEnd);
            String trimmed = current.trim();
            // Lightweight Python layout cues, not a syntax parser.
            boolean boundary = trimmed.isEmpty() || next.trim().isEmpty()
                    || indent(next) < indent(current) || i == code.length() - 1;
            lineKinds[i] = (byte) (boundary ? 2 : trimmed.endsWith(":") ? 1 : 0);
            start = i + 1;
        }
    }

    public long delayAfter(int index) {
        if (index < 0 || index >= code.length()) throw new IllegalArgumentException("Invalid character index");
        char current = code.charAt(index);
        if (!varied) return current == '\n' ? Math.max(20, lineMillis) : baseMillis;
        if (current == '\n') {
            burstLeft = 0;
            long delay = Math.round(lineMillis * between(0.65, 1.45));
            if (lineKinds[index] == 2) delay += Math.round(between(1800, 4200));
            else if (lineKinds[index] == 1) delay += Math.round(between(450, 1100));
            return Math.max(20, delay);
        }
        if (burstLeft-- <= 0) {
            // Correlated bursts: neighboring characters share a pace instead of independent noise.
            pace = between(0.65, 1.30);
            burstLeft = 3 + random.nextInt(6);
        }
        double delay = baseMillis * pace * between(0.82, 1.18);
        char next = index + 1 < code.length() ? code.charAt(index + 1) : '\n';
        if (isWord(current) && !isWord(next) && next != '\n') {
            delay += between(70, 220);
            if (random.nextDouble() < 0.12) delay += between(250, 700);
        } else if (",:=+-*/<>".indexOf(current) >= 0) delay += between(60, 200);
        return Math.max(20, Math.round(delay));
    }

    private double between(double low, double high) { return low + random.nextDouble() * (high - low); }
    private static boolean isWord(char c) { return Character.isLetterOrDigit(c) || c == '_'; }
    private static int indent(String line) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == ' ') i++;
        return i;
    }
}
