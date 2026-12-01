import com.gladbox.driftscroll.TypingRhythm;
import java.util.Random;
import java.util.HashSet;

public class TypingRhythmTest {
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    public static void main(String[] args) {
        String code = "def sort(values):\n    result = values.copy()\n    return result\n\nprint(sort([3, 1, 2]))\n";
        TypingRhythm fixed = new TypingRhythm(code, 80, 2, false, new Random(42));
        for (int i = 0; i < code.length(); i++) check(fixed.delayAfter(i) == (code.charAt(i) == '\n' ? 2000 : 80), "Fixed timing changed");
        TypingRhythm varied = new TypingRhythm(code, 80, 2, true, new Random(42));
        HashSet<Long> timings = new HashSet<>();
        int first = code.indexOf('\n'), ordinary = code.indexOf('\n', first + 1), end = code.indexOf('\n', ordinary + 1);
        long ordinaryTotal = 0, blockTotal = 0;
        for (int pass = 0; pass < 1000; pass++) {
            StringBuilder output = new StringBuilder();
            for (int i = 0; i < code.length(); i++) {
                long delay = varied.delayAfter(i);
                check(delay >= 20 && delay < 10000, "Invalid delay");
                if (i == ordinary) ordinaryTotal += delay;
                if (i == end) blockTotal += delay;
                if (code.charAt(i) != '\n') timings.add(delay);
                output.append(code.charAt(i));
            }
            check(output.toString().equals(code), "Code content changed");
        }
        check(timings.size() > 30, "Insufficient timing variation");
        check(blockTotal > ordinaryTotal * 1.8, "Missing block pauses");
        TypingRhythm zero = new TypingRhythm("x\n", 20, 0, true, new Random(8));
        check(zero.delayAfter(0) >= 20 && zero.delayAfter(1) >= 1800, "Zero base delays broke pacing");
        TypingRhythm large = new TypingRhythm("x\n", Integer.MAX_VALUE, Integer.MAX_VALUE, true, new Random(8));
        check(large.delayAfter(0) > 0 && large.delayAfter(1) > Integer.MAX_VALUE, "Large values overflowed");
        TypingRhythm a = new TypingRhythm(code, 80, 2, true, new Random(2));
        TypingRhythm b = new TypingRhythm(code, 80, 2, true, new Random(2));
        for (int i = 0; i < code.length(); i++) check(a.delayAfter(i) == b.delayAfter(i), "Seeded test is not reproducible");
        System.out.println("PASS: fixed timing, varied bursts, longer block pauses, 1,000 repeated programs, zero line delay, large values and deterministic checks.");
    }
}
