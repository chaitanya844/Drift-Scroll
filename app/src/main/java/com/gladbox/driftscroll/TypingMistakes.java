package com.gladbox.driftscroll;

import java.util.Random;

/** Occasional adjacent-letter substitutions; whitespace and symbols are never mistyped. */
public final class TypingMistakes {
    private final Random random;
    private int cooldown = 25;
    public TypingMistakes(Random random) { this.random = random; }
    public char replacement(char original) {
        char lower = Character.toLowerCase(original);
        if (lower < 'a' || lower > 'z') return 0;
        if (cooldown > 0) { cooldown--; return 0; }
        if (random.nextDouble() >= 0.025) return 0;
        String row = "qwertyuiop".indexOf(lower) >= 0 ? "qwertyuiop" : "asdfghjkl".indexOf(lower) >= 0 ? "asdfghjkl" : "zxcvbnm";
        int at = row.indexOf(lower);
        int neighbor = at == 0 ? 1 : at == row.length() - 1 ? at - 1 : at + (random.nextBoolean() ? 1 : -1);
        cooldown = 30 + random.nextInt(51);
        char replacement = row.charAt(neighbor);
        return Character.isUpperCase(original) ? Character.toUpperCase(replacement) : replacement;
    }
    public long noticeDelay() { return 250 + random.nextInt(501); }
    public long retypeDelay() { return 80 + random.nextInt(181); }
}
