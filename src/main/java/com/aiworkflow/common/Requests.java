package com.aiworkflow.common;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

public final class Requests {
    private Requests() {}

    public static Map<String, Object> one(JdbcTemplate db, String sql, Object... args) {
        var rows = db.queryForList(sql, args);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        }
        return rows.getFirst();
    }

    public static void bad(String msg) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    public static void conflict(String msg) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, msg);
    }
}
