package com.quizer.backend.ping;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ping")
public class PingController {

  @GetMapping
  public PingResponse ping() {
    return new PingResponse("ok");
  }

  public record PingResponse(String status) {}
}
