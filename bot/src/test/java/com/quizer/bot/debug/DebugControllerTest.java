package com.quizer.bot.debug;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quizer.bot.debug.DebugSendService.SendOutcome;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class DebugControllerTest {

  @Nested
  @WebMvcTest(controllers = DebugController.class, properties = "quiz.debug-api-enabled=true")
  @ActiveProfiles("test")
  class Enabled {

    @Autowired MockMvc mockMvc;
    @MockitoBean DebugSendService service;

    @Test
    void sendsToTheGivenChat() throws Exception {
      when(service.send(42L)).thenReturn(List.of(new SendOutcome(42L, "SENT")));

      mockMvc
          .perform(post("/internal/debug/send").param("chatId", "42"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$[0].chatId").value(42))
          .andExpect(jsonPath("$[0].result").value("SENT"));
    }

    @Test
    void sendsToEveryoneWithoutChatId() throws Exception {
      when(service.send(null)).thenReturn(List.of(new SendOutcome(1L, "SENT")));

      mockMvc
          .perform(post("/internal/debug/send"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$[0].chatId").value(1));
    }
  }

  @Nested
  @WebMvcTest(controllers = DebugController.class)
  @ActiveProfiles("test")
  class Disabled {

    @Autowired MockMvc mockMvc;
    @MockitoBean DebugSendService service;

    @Test
    void isNotExposedByDefault() throws Exception {
      mockMvc.perform(post("/internal/debug/send")).andExpect(status().isNotFound());
    }
  }
}
