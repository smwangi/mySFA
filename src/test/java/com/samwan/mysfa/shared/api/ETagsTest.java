package com.samwan.mysfa.shared.api;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ETagsTest {

    @Test
    void acceptsMatchingTagWildcardOrListContainingIt() {
        assertThatCode(() -> ETags.requireMatch("\"3\"", 3)).doesNotThrowAnyException();
        assertThatCode(() -> ETags.requireMatch("*", 3)).doesNotThrowAnyException();
        assertThatCode(() -> ETags.requireMatch("\"1\", \"3\"", 3)).doesNotThrowAnyException();
    }

    @Test
    void missingHeaderIs428() {
        assertProblem(() -> ETags.requireMatch(null, 3), ProblemType.PRECONDITION_REQUIRED);
        assertProblem(() -> ETags.requireMatch(" ", 3), ProblemType.PRECONDITION_REQUIRED);
    }

    @Test
    void staleOrWeakTagIs412() {
        assertProblem(() -> ETags.requireMatch("\"2\"", 3), ProblemType.PRECONDITION_FAILED);
        assertProblem(() -> ETags.requireMatch("W/\"3\"", 3), ProblemType.PRECONDITION_FAILED);
    }

    private static void assertProblem(ThrowingCallable call, ProblemType type) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, e -> org.assertj.core.api.Assertions.assertThat(e.type()).isEqualTo(type));
    }
}
