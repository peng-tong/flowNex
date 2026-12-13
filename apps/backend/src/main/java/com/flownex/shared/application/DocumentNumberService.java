package com.flownex.shared.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
public class DocumentNumberService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final JdbcTemplate jdbcTemplate;

    public DocumentNumberService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String next(String prefix) {
        Long sequence = jdbcTemplate.queryForObject(
                "select nextval('doc_number_seq')",
                Long.class
        );
        long value = sequence == null ? 1L : sequence;
        return prefix + LocalDate.now().format(DATE_FORMAT)
                + String.format("%012d", value);
    }
}
