package catraca.accounts.domain;

public interface PartnerKeys {

    void addIfAbsent(PartnerKey key);

    /** @param hash as {@link PartnerKey#hashOf} gives it */
    boolean contains(String hash);
}
