package catraca.accounts.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.accounts.domain.Account;
import catraca.accounts.domain.Accounts;
import catraca.accounts.domain.Email;
import catraca.accounts.domain.EmailAlreadyRegistered;
import catraca.accounts.domain.PersonName;
import catraca.accounts.domain.Role;

@Repository
class JdbcAccounts implements Accounts {

    private final JdbcClient db;

    JdbcAccounts(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Optional<Account> findByEmail(Email email) {
        return db.sql("SELECT id, name, email, password_hash, role FROM accounts WHERE email = :email")
                .param("email", email.value())
                .query(JdbcAccounts::toAccount)
                .optional();
    }

    @Override
    public void add(Account account) {
        try {
            db.sql("""
                    INSERT INTO accounts (id, name, email, password_hash, role)
                    VALUES (:id, :name, :email, :passwordHash, :role)
                    """)
                    .param("id", account.id())
                    .param("name", account.name().value())
                    .param("email", account.email().value())
                    .param("passwordHash", account.passwordHash())
                    .param("role", account.role().name())
                    .update();
        } catch (DuplicateKeyException duplicate) {
            throw new EmailAlreadyRegistered();
        }
    }

    private static Account toAccount(ResultSet row, int index) throws SQLException {
        return new Account(
                row.getObject("id", UUID.class),
                PersonName.of(row.getString("name")),
                Email.of(row.getString("email")),
                row.getString("password_hash"),
                Role.valueOf(row.getString("role")));
    }
}
