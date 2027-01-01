package catraca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class CatracaApplicationTest {

    @Test
    void seedOnlyModeSeedsAndEndsWithoutStartingTheServer(CapturedOutput output) {
        try (var context = CatracaApplication.start("--seed-only")) {
            assertThat(context.isActive()).isFalse();
        }

        assertThat(output).contains("Seed finished").doesNotContain("Tomcat");
        assertThat(output).doesNotContain("parceiro1").doesNotContain("organizador1").doesNotContain("$2a$");
    }
}
