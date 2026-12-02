package com.smartexam.service;

import com.smartexam.dao.Database;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;

class PostgresFlowTest {
    @Test void fullFlowRunsOnPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            SmartExamFlowTest.runFlow(new Database(postgres.getJdbcUrl("postgres", "postgres")));
        }
    }
}
