package com.quizer.bot.config;

import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RandomConfig {

  @Bean
  RandomGenerator randomGenerator() {
    return RandomGenerator.getDefault();
  }
}
