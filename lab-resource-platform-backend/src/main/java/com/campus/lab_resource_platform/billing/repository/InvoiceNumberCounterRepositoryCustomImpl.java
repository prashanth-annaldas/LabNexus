package com.campus.lab_resource_platform.billing.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class InvoiceNumberCounterRepositoryCustomImpl
        implements InvoiceNumberCounterRepositoryCustom {

    private final JdbcTemplate jdbcTemplate;

    public InvoiceNumberCounterRepositoryCustomImpl(
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Long getNextNumber(Integer year) {

        String sql = """
                INSERT INTO invoice_number_counters
                    (invoice_year, last_number, version)
                VALUES (?, 1, 0)
                ON CONFLICT (invoice_year)
                DO UPDATE SET
                    last_number =
                        invoice_number_counters.last_number + 1,
                    version =
                        invoice_number_counters.version + 1
                RETURNING last_number
                """;

        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                year
        );
    }
}