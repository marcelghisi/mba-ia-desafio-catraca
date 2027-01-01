package catraca.platform;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import catraca.accounts.domain.Accounts;
import catraca.support.Json;

@SpringBootTest
@AutoConfigureMockMvc
class UnexpectedFailureTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    Accounts accounts;

    @BeforeEach
    void breakTheDatabase() {
        when(accounts.findByEmail(any())).thenThrow(new IllegalStateException("detalhe interno"));
    }

    @Test
    void causeStaysOutOfTheResponse() throws Exception {
        mvc.perform(post("/api/internal/accounts").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Json.registration("Ana", "ana@example.com", "x")))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(is("{\"error\":\"internal_error\"}")));
    }

    @Test
    void loginThatCannotBeCheckedIsNotAWrongPassword() throws Exception {
        mvc.perform(post("/api/internal/session").with(csrf()).param("email", "ana@example.com").param("password", "x"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(is("{\"error\":\"internal_error\"}")));
    }
}
