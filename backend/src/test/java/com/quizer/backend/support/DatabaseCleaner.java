package com.quizer.backend.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseCleaner {

  private final JdbcTemplate jdbc;

  public DatabaseCleaner(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** CASCADE also clears every table that references topics. */
  public void clean() {
    jdbc.execute("TRUNCATE TABLE quiz.topic RESTART IDENTITY CASCADE");
  }
}
