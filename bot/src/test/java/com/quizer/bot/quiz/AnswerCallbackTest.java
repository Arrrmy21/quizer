package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnswerCallbackTest {

  @Test
  void roundTrips() {
    var callback = new AnswerCallback(123456789L, 42L, List.of(2, 0, 3, 1), 1);

    assertThat(callback.format()).isEqualTo("a:123456789:42:2031:1");
    assertThat(AnswerCallback.parse(callback.format())).contains(callback);
    assertThat(callback.chosenPosition()).isZero();
  }

  @Test
  void fitsTelegramLimitForLargeIds() {
    var callback = new AnswerCallback(Long.MAX_VALUE, Long.MAX_VALUE, List.of(3, 2, 1, 0), 3);

    assertThat(callback.format().getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
  }

  @Test
  void rejectsMalformedData() {
    assertThat(AnswerCallback.parse("a:1:2:301")).isEmpty();
    assertThat(AnswerCallback.parse("a:x:2:012:0")).isEmpty();
    assertThat(AnswerCallback.parse("a:1:2:012:5")).isEmpty();
    assertThat(AnswerCallback.parse("t:d")).isEmpty();
  }
}
