package catraca.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import catraca.accounts.application.AuthenticatePartner;

@SpringBootTest
class AuthenticatePartnerTest {

    @Autowired
    AuthenticatePartner authenticatePartner;

    @Test
    void onlyTheSeededKeyIsAccepted() {
        assertThat(authenticatePartner.accepts("parceiro1")).isTrue();

        for (String wrong : new String[] {"PARCEIRO1", "parceiro1 ", "chave-errada", "", " ", null}) {
            assertThat(authenticatePartner.accepts(wrong)).as("'%s'", wrong).isFalse();
        }
    }
}
