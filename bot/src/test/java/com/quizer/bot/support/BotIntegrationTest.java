package com.quizer.bot.support;

import com.quizer.bot.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full bot context against a Testcontainers Postgres, Telegram polling disabled and a movable
 * clock. Tests replace {@code BotMessenger} with a mock.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestClockConfig.class})
public @interface BotIntegrationTest {}
