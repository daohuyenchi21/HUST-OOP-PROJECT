package com.smartexam.dao;

import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.Optional;

public final class SessionDao {
    private final Database database;

    public SessionDao(Database database) { this.database = database; }

    public void create(String tokenHash, long userId, Instant expiresAt) {
        database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM sessions WHERE expires_at < ?")) {
                s.setString(1, Instant.now().toString());
                s.executeUpdate();
            }
            try (PreparedStatement s = c.prepareStatement("INSERT INTO sessions(token_hash,user_id,expires_at) VALUES(?,?,?)")) {
                s.setString(1, tokenHash);
                s.setLong(2, userId);
                s.setString(3, expiresAt.toString());
                s.executeUpdate();
            }
            return null;
        });
    }

    public Optional<Long> findUserId(String tokenHash) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT user_id FROM sessions WHERE token_hash=? AND expires_at>?")) {
                s.setString(1, tokenHash);
                s.setString(2, Instant.now().toString());
                try (var r = s.executeQuery()) { return r.next() ? Optional.of(r.getLong(1)) : Optional.<Long>empty(); }
            }
        });
    }

    public void delete(String tokenHash) {
        database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM sessions WHERE token_hash=?")) {
                s.setString(1, tokenHash);
                s.executeUpdate();
            }
            return null;
        });
    }
}
