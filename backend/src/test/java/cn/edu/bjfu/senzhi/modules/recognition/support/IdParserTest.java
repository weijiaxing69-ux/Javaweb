package cn.edu.bjfu.senzhi.modules.recognition.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import org.junit.jupiter.api.Test;

class IdParserTest {

    @Test
    void preservesIdentifierBeyondJavaScriptSafeIntegerRange() {
        assertThat(IdParser.require("9007199254740993", "fileId")).isEqualTo(9007199254740993L);
    }

    @Test
    void rejectsZeroIdentifier() {
        assertThatThrownBy(() -> IdParser.require("0", "fileId"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("fileId");
    }

    @Test
    void treatsBlankOptionalIdentifierAsNull() {
        assertThat(IdParser.optional("", "speciesId")).isNull();
        assertThat(IdParser.optional(null, "speciesId")).isNull();
    }
}
