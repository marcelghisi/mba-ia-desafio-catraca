package catraca.accounts.application;

import org.springframework.stereotype.Service;

import catraca.accounts.domain.PartnerKey;
import catraca.accounts.domain.PartnerKeys;

/** Decides whether whoever sent a key is a partner. */
@Service
public class AuthenticatePartner {

    private final PartnerKeys partnerKeys;

    public AuthenticatePartner(PartnerKeys partnerKeys) {
        this.partnerKeys = partnerKeys;
    }

    /** @param rawKey as it came; null when there was none */
    public boolean accepts(String rawKey) {
        return rawKey != null && partnerKeys.contains(PartnerKey.hashOf(rawKey));
    }
}
