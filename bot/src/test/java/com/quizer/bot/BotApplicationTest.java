package com.quizer.bot;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class BotApplicationTest {

  @Autowired JdbcTemplate jdbcTemplate;

  @Test
  void flywayCreatesBotSchema() {
    Integer count =
        jdbcTemplate.queryForObject(
            "select count(*) from information_schema.tables"
                + " where table_schema = 'bot' and table_name = 'flyway_schema_history'",
            Integer.class);
    assertThat(count).isEqualTo(1);
  }
}
