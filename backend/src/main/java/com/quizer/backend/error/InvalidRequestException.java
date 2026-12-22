package com.quizer.backend.error;

import java.util.List;

/** A request that passed bean validation but breaks a domain rule. */
public class InvalidRequestException extends RuntimeException {

  private final List<FieldViolation> violations;

  public InvalidRequestException(String field, String message) {
    this(List.of(new FieldViolation(field, message)));
  }

  public InvalidRequestException(List<FieldViolation> violations) {
    super(violations.isEmpty() ? "Invalid request" : violations.getFirst().message());
    this.violations = List.copyOf(violations);
  }

  public List<FieldViolation> violations() {
    return violations;
  }
}
