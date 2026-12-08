package com.samwan.mysfa.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Test vectors from RFC 7386, Appendix A. */
class JsonMergePatchTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"a\":\"b\"}                | {\"a\":\"c\"}              | {\"a\":\"c\"}",
            "{\"a\":\"b\"}                | {\"b\":\"c\"}              | {\"a\":\"b\",\"b\":\"c\"}",
            "{\"a\":\"b\"}                | {\"a\":null}               | {}",
            "{\"a\":\"b\",\"b\":\"c\"}    | {\"a\":null}               | {\"b\":\"c\"}",
            "{\"a\":[\"b\"]}              | {\"a\":\"c\"}              | {\"a\":\"c\"}",
            "{\"a\":\"c\"}                | {\"a\":[\"b\"]}            | {\"a\":[\"b\"]}",
            "{\"a\":{\"b\":\"c\"}}        | {\"a\":{\"b\":\"d\",\"c\":null}} | {\"a\":{\"b\":\"d\"}}",
            "{\"a\":[{\"b\":\"c\"}]}      | {\"a\":[1]}                | {\"a\":[1]}",
            "[\"a\",\"b\"]                | [\"c\",\"d\"]              | [\"c\",\"d\"]",
            "{\"a\":\"b\"}                | [\"c\"]                    | [\"c\"]",
            "{\"e\":null}                 | {\"a\":1}                  | {\"e\":null,\"a\":1}",
            "[1,2]                        | {\"a\":\"b\",\"c\":null}   | {\"a\":\"b\"}",
            "{}                           | {\"a\":{\"bb\":{\"ccc\":null}}} | {\"a\":{\"bb\":{}}}"
    })
    void appliesRfc7386Examples(String target, String patch, String expected) {
        JsonNode result = JsonMergePatch.apply(JSON.readTree(target), JSON.readTree(patch));
        assertThat(result).isEqualTo(JSON.readTree(expected));
    }

    @org.junit.jupiter.api.Test
    void doesNotModifyTheTarget() {
        JsonNode target = JSON.readTree("{\"a\":\"b\"}");
        JsonMergePatch.apply(target, JSON.readTree("{\"a\":null}"));
        assertThat(target).isEqualTo(JSON.readTree("{\"a\":\"b\"}"));
    }
}
