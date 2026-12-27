/*
 * Copyright (C) 2020 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab.debug;

import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import com.github.mylibrelab.debug.VSValueFormatter.FormattedValue;

/**
 * An unconditional or conditional breakpoint attached to a circuit element or wire.
 */
public final class Breakpoint {

    public static final String SYNTAX_HELP =
            "Examples: > 3.3, <= 0, == true, != 0, contains ERR, changed (blank = always)";

    private static final double EPSILON = 1e-9;

    public enum Operator {
        ALWAYS,
        GT,
        GE,
        LT,
        LE,
        EQ,
        NE,
        CONTAINS,
        CHANGED
    }

    private final int scopeId;
    private final int elementId;
    private final WireKey wireKey;
    private final String conditionText;
    private final Operator operator;
    private final String operandText;
    private final double operandNumeric;
    private final boolean hasNumericOperand;
    private final AtomicLong hitCount = new AtomicLong();
    private volatile boolean enabled = true;
    private volatile String lastRawValue;
    private volatile boolean hasLastValue;

    private Breakpoint(final int scopeId, final int elementId, final WireKey wireKey,
            final String conditionText) {
        this.scopeId = scopeId;
        this.elementId = elementId;
        this.wireKey = wireKey;
        this.conditionText = conditionText == null ? "" : conditionText.trim();
        ParsedCondition parsed = parseCondition(this.conditionText);
        this.operator = parsed.operator;
        this.operandText = parsed.operandText;
        this.operandNumeric = parsed.operandNumeric;
        this.hasNumericOperand = parsed.hasNumericOperand;
    }

    public static Breakpoint forElement(final int scopeId, final int elementId, final String condition) {
        return new Breakpoint(scopeId, elementId, null, condition);
    }

    public static Breakpoint forWire(final WireKey wireKey, final String condition) {
        Objects.requireNonNull(wireKey, "wireKey");
        return new Breakpoint(wireKey.scopeId(), -1, wireKey, condition);
    }

    public int getScopeId() {
        return scopeId;
    }

    public int getElementId() {
        return elementId;
    }

    public WireKey getWireKey() {
        return wireKey;
    }

    public boolean isWireBreakpoint() {
        return wireKey != null;
    }

    public boolean isConditional() {
        return operator != Operator.ALWAYS;
    }

    public String getConditionText() {
        return conditionText;
    }

    public Operator getOperator() {
        return operator;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(final boolean enabled) {
        this.enabled = enabled;
    }

    public long getHitCount() {
        return hitCount.get();
    }

    public void resetRunState() {
        hitCount.set(0);
        hasLastValue = false;
        lastRawValue = null;
    }

    /**
     * Evaluates this breakpoint against the incoming formatted wire value.
     *
     * @return {@code true} if enabled and the condition matches.
     */
    public boolean evaluate(final FormattedValue value) {
        if (!enabled) {
            return false;
        }
        boolean matched = matches(value);
        if (matched) {
            hitCount.incrementAndGet();
        }
        return matched;
    }

    private boolean matches(final FormattedValue value) {
        switch (operator) {
            case ALWAYS:
                return true;
            case CHANGED:
                return evaluateChanged(value);
            case CONTAINS:
                return value.rawText().toLowerCase(Locale.ROOT)
                        .contains(operandText.toLowerCase(Locale.ROOT));
            case EQ:
                return evaluateEquality(value, true);
            case NE:
                return evaluateEquality(value, false);
            case GT, GE, LT, LE:
                return evaluateOrder(value);
            default:
                return false;
        }
    }

    private boolean evaluateChanged(final FormattedValue value) {
        String current = value.rawText();
        if (!hasLastValue) {
            hasLastValue = true;
            lastRawValue = current;
            return false;
        }
        boolean changed = !Objects.equals(lastRawValue, current);
        lastRawValue = current;
        return changed;
    }

    private boolean evaluateEquality(final FormattedValue value, final boolean expectEqual) {
        boolean eq;
        if (value.hasNumericValue() && hasNumericOperand) {
            eq = Math.abs(value.numericValue() - operandNumeric) <= EPSILON;
        } else {
            eq = value.rawText().equalsIgnoreCase(operandText);
        }
        return expectEqual == eq;
    }

    private boolean evaluateOrder(final FormattedValue value) {
        if (!value.hasNumericValue() || !hasNumericOperand) {
            return false;
        }
        double actual = value.numericValue();
        switch (operator) {
            case GT:
                return actual > operandNumeric;
            case GE:
                return actual >= operandNumeric - EPSILON;
            case LT:
                return actual < operandNumeric;
            case LE:
                return actual <= operandNumeric + EPSILON;
            default:
                return false;
        }
    }

    private static final class ParsedCondition {
        final Operator operator;
        final String operandText;
        final double operandNumeric;
        final boolean hasNumericOperand;

        ParsedCondition(final Operator operator, final String operandText) {
            this.operator = operator;
            this.operandText = operandText;
            double parsed = Double.NaN;
            boolean numeric = false;
            if (!operandText.isEmpty()) {
                try {
                    parsed = Double.parseDouble(operandText);
                    numeric = !Double.isNaN(parsed);
                } catch (NumberFormatException ignored) {
                    if ("true".equalsIgnoreCase(operandText)) {
                        parsed = 1.0;
                        numeric = true;
                    } else if ("false".equalsIgnoreCase(operandText)) {
                        parsed = 0.0;
                        numeric = true;
                    }
                }
            }
            this.operandNumeric = parsed;
            this.hasNumericOperand = numeric;
        }
    }

    private static ParsedCondition parseCondition(final String trimmed) {
        if (trimmed.isEmpty()) {
            return new ParsedCondition(Operator.ALWAYS, "");
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if ("changed".equals(lower)) {
            return new ParsedCondition(Operator.CHANGED, "");
        }
        if (lower.startsWith("contains ")) {
            return new ParsedCondition(Operator.CONTAINS, stripQuotes(trimmed.substring(9).trim()));
        }
        return parseSymbolicOperator(trimmed);
    }

    private static ParsedCondition parseSymbolicOperator(final String trimmed) {
        if (trimmed.startsWith(">=")) {
            return new ParsedCondition(Operator.GE, stripQuotes(trimmed.substring(2).trim()));
        }
        if (trimmed.startsWith("<=")) {
            return new ParsedCondition(Operator.LE, stripQuotes(trimmed.substring(2).trim()));
        }
        if (trimmed.startsWith("==")) {
            return new ParsedCondition(Operator.EQ, stripQuotes(trimmed.substring(2).trim()));
        }
        if (trimmed.startsWith("!=")) {
            return new ParsedCondition(Operator.NE, stripQuotes(trimmed.substring(2).trim()));
        }
        if (trimmed.startsWith(">")) {
            return new ParsedCondition(Operator.GT, stripQuotes(trimmed.substring(1).trim()));
        }
        if (trimmed.startsWith("<")) {
            return new ParsedCondition(Operator.LT, stripQuotes(trimmed.substring(1).trim()));
        }
        if (trimmed.startsWith("=")) {
            return new ParsedCondition(Operator.EQ, stripQuotes(trimmed.substring(1).trim()));
        }
        return new ParsedCondition(Operator.EQ, stripQuotes(trimmed));
    }

    private static String stripQuotes(final String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\""))
                || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
