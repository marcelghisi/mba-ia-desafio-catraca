package catraca.accounts.infrastructure;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.accounts.domain.PartnerKey;
import catraca.accounts.domain.PartnerKeys;

@Repository
class JdbcPartnerKeys implements PartnerKeys {

    private final JdbcClient db;

    JdbcPartnerKeys(JdbcClient db) {
        this.db = db;
    }

    @Override
    public void addIfAbsent(PartnerKey key) {
        db.sql("INSERT INTO partner_keys (name, key_hash) VALUES (:name, :hash) ON CONFLICT (key_hash) DO NOTHING")
                .param("name", key.partnerName())
                .param("hash", key.hash())
                .update();
    }

    @Override
    public boolean contains(String hash) {
        return db.sql("SELECT EXISTS (SELECT 1 FROM partner_keys WHERE key_hash = :hash)")
                .param("hash", hash)
                .query(Boolean.class)
                .single();
    }
}
