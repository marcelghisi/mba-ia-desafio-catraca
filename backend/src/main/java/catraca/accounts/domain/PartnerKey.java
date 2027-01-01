package catraca.accounts.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Key of a partner of the API. Only its SHA-256 exists here; the key itself is never kept. */
public record PartnerKey(String partnerName, String hash) {

    public static PartnerKey of(String partnerName, String rawKey) {
        return new PartnerKey(partnerName, sha256(rawKey));
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java runtime has SHA-256", impossible);
        }
    }
}
