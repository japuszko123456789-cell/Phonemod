package dev.blockphone.games;

import java.math.BigDecimal;
import java.math.MathContext;

/** The sum being typed and its answer. Times and divide go before plus and minus. */
public final class Calculator {
    private static final String OPERATORS = "+-\u00d7\u00f7";
    private static final MathContext DIGITS = new MathContext(10);
    private String sum = "";
    private String answered = "";
    private boolean done;

    public String sum() { return done ? answered + " =" : ""; }
    public String shown() { return sum.isEmpty() ? "0" : sum; }

    public void press(char key) {
        if (key == '*' || key == 'x') key = '\u00d7';
        if (key == '/') key = '\u00f7';
        if (key == ',') key = '.';
        if (key == 'C' || key == 'c') {
            sum = "";
            done = false;
        } else if (key == '<') {
            sum = done || sum.length() < 2 || sum.equals("Error") ? "" : sum.substring(0, sum.length() - 1);
            done = false;
        } else if (key == '=') {
            equals();
        } else if (key == '%') {
            percent();
        } else if (OPERATORS.indexOf(key) >= 0) {
            operator(key);
        } else if (key == '.' || key >= '0' && key <= '9') {
            digit(key);
        }
    }

    private void digit(char key) {
        if (done || sum.equals("Error")) {
            sum = "";
            done = false;
        }
        if (sum.length() >= 40) return;
        String number = sum.substring(lastNumber());
        if (key == '.') {
            if (number.contains(".") || number.contains("E")) return;
            if (number.isEmpty() || number.equals("-")) sum += "0";
        } else if (number.equals("0") || number.equals("-0")) {
            sum = sum.substring(0, sum.length() - 1);
        }
        sum += key;
    }

    private void operator(char key) {
        if (sum.equals("Error")) sum = "";
        done = false;
        if (sum.isEmpty()) {
            if (key == '-') sum = "-";
            return;
        }
        // A new operator replaces the one just typed.
        while (!sum.isEmpty() && (OPERATORS.indexOf(sum.charAt(sum.length() - 1)) >= 0 || sum.endsWith("."))) {
            sum = sum.substring(0, sum.length() - 1);
        }
        if (!sum.isEmpty()) sum += key;
    }

    /** Where the number being typed begins, counting its minus sign. */
    private int lastNumber() {
        int i = sum.length();
        while (i > 0) {
            char c = sum.charAt(i - 1);
            if (OPERATORS.indexOf(c) >= 0 && !(i > 1 && sum.charAt(i - 2) == 'E')) {
                boolean sign = c == '-' && (i == 1 || OPERATORS.indexOf(sum.charAt(i - 2)) >= 0);
                return sign ? i - 1 : i;
            }
            i--;
        }
        return 0;
    }

    private void percent() {
        int from = lastNumber();
        try {
            sum = sum.substring(0, from) + text(new BigDecimal(sum.substring(from)).movePointLeft(2));
            done = false;
        } catch (NumberFormatException ignored) {
            // Nothing to take a percentage of yet.
        }
    }

    private static String text(BigDecimal value) {
        BigDecimal short_ = value.round(DIGITS).stripTrailingZeros();
        return Math.abs(short_.scale()) > 14 ? short_.toString().replace("E+", "E") : short_.toPlainString();
    }

    private void equals() {
        while (!sum.isEmpty() && (OPERATORS.indexOf(sum.charAt(sum.length() - 1)) >= 0 || sum.endsWith("."))) {
            sum = sum.substring(0, sum.length() - 1);
        }
        if (sum.isEmpty() || done) return;
        try {
            String answer = text(value());
            answered = sum;
            sum = answer;
            done = true;
        } catch (ArithmeticException | NumberFormatException error) {
            answered = sum;
            sum = "Error";
            done = true;
        }
    }

    private BigDecimal value() {
        BigDecimal total = BigDecimal.ZERO, term = null;
        char pending = '+', join = '+';
        int start = 0;
        for (int i = 1; i <= sum.length(); i++) {
            char c = i < sum.length() ? sum.charAt(i) : '=';
            boolean ends = c == '=' || OPERATORS.indexOf(c) >= 0
                    && OPERATORS.indexOf(sum.charAt(i - 1)) < 0 && sum.charAt(i - 1) != 'E';
            if (!ends) continue;
            BigDecimal number = new BigDecimal(sum.substring(start, i));
            if (pending == '\u00d7') term = term.multiply(number, DIGITS);
            else if (pending == '\u00f7') term = term.divide(number, DIGITS);
            else {
                if (term != null) total = join == '-' ? total.subtract(term) : total.add(term);
                join = pending;
                term = number;
            }
            pending = c;
            start = i + 1;
        }
        return join == '-' ? total.subtract(term) : total.add(term);
    }
}
