package app.nextset.gym;

import java.math.BigDecimal;

final class SetEntryInput {
    private static final BigDecimal MAX_WEIGHT = BigDecimal.valueOf(9999);

    static Integer whole(String text) {
        try {
            int value = Integer.parseInt(text.trim());
            return value >= 1 && value <= 3600 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static String weight(String text) {
        String normalized = text.trim().replace(',', '.');
        // Plain decimal only; do not expand exponent notation from pasted text.
        if (!normalized.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")) return null;
        try {
            BigDecimal value = new BigDecimal(normalized);
            return value.signum() >= 0 && value.compareTo(MAX_WEIGHT) <= 0
                    ? value.stripTrailingZeros().toPlainString() : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private SetEntryInput() {}
}
