package com.quizer.bot.debug;

import com.quizer.bot.debug.DebugSendService.SendOutcome;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Debug API, off unless {@code quiz.debug-api-enabled=true}. Reachable only inside the Compose
 * network: the bot publishes no port.
 */
@RestController
@RequestMapping("/internal/debug")
@ConditionalOnProperty(name = "quiz.debug-api-enabled", havingValue = "true")
public class DebugController {

  private final DebugSendService service;

  public DebugController(DebugSendService service) {
    this.service = service;
  }

  @PostMapping("/send")
  public List<SendOutcome> send(@RequestParam(required = false) Long chatId) {
    return service.send(chatId);
  }
}
