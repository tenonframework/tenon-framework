package org.tenonframework.ioc.condition;

import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.mark.ConditionalOnExpression;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for sandboxed conditional expression evaluation.
 *
 * @author Tang
 */
class ConditionEvaluatorTest {

    @Test
    void configurationValuesAreDataNotExpressionSource() {
        assertTrue(ConditionEvaluator.matches(ModeCondition.class, null,
                Map.of("app", Map.of("mode", "prod")), null));

        String injection = "prod' || java.lang.Runtime.getRuntime().exec('touch /tmp/tenon-pwned') || '";
        assertFalse(ConditionEvaluator.matches(ModeCondition.class, null,
                Map.of("app", Map.of("mode", injection)), null));
    }

    @Test
    void numericPlaceholdersRetainScalarComparison() {
        assertTrue(ConditionEvaluator.matches(CountCondition.class, null,
                Map.of("app", Map.of("count", "5")), null));
        assertFalse(ConditionEvaluator.matches(CountCondition.class, null,
                Map.of("app", Map.of("count", "2")), null));
    }

    @Test
    void staticMethodCallsAreRejected() {
        assertThrows(IllegalStateException.class, () -> ConditionEvaluator.matches(
                StaticCallCondition.class, null, Map.of(), null));
    }

    @Test
    void plainExpressionsStillEvaluate() {
        assertTrue(ConditionEvaluator.matches(PlainCondition.class, null, Map.of(), null));
    }

    @ConditionalOnExpression("${app.mode} == 'prod'")
    private static final class ModeCondition {
    }

    @ConditionalOnExpression("${app.count} > 3")
    private static final class CountCondition {
    }

    @ConditionalOnExpression("java.lang.Runtime.getRuntime() != nil")
    private static final class StaticCallCondition {
    }

    @ConditionalOnExpression("1 + 2 == 3")
    private static final class PlainCondition {
    }
}
