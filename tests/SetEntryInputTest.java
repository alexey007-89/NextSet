package app.nextset.gym;

import java.util.Objects;

/** Dependency-free host check; run tests/check_set_entry_input.sh. */
public final class SetEntryInputTest {
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    public static void main(String[] args) {
        equal(1, SetEntryInput.whole("1"));
        equal(3600, SetEntryInput.whole("3600"));
        equal(42, SetEntryInput.whole(" 42 "));
        for (String invalid : new String[] {"", " ", "0", "-1", "3601", "1.5", "1,5", "2147483648", "abc"}) {
            equal(null, SetEntryInput.whole(invalid));
        }

        equal("0", SetEntryInput.weight("0"));
        equal("0", SetEntryInput.weight("-0"));
        equal("9999", SetEntryInput.weight("9999"));
        equal("62.5", SetEntryInput.weight(" 62,50 "));
        equal("62.5", SetEntryInput.weight("62.50"));
        equal("0.5", SetEntryInput.weight(".5"));
        equal("5", SetEntryInput.weight("5,"));
        for (String invalid : new String[] {"", " ", ".", ",", "-0.01", "9999.01", "1..2", "1.2,3", "1e-1000000000", "NaN"}) {
            equal(null, SetEntryInput.weight(invalid));
        }
        System.out.println("SetEntryInput: 30 cases passed");
    }
}
