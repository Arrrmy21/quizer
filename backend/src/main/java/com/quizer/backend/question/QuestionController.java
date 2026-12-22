package com.quizer.backend.question;

import com.quizer.backend.common.PageResponse;
import com.quizer.backend.question.QuestionDtos.ImportItem;
import com.quizer.backend.question.QuestionDtos.ImportResult;
import com.quizer.backend.question.QuestionDtos.QuestionRequest;
import com.quizer.backend.question.QuestionDtos.QuestionResponse;
import com.quizer.backend.question.QuestionDtos.QuestionSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/questions")
public class QuestionController {

  private final QuestionService questionService;
  private final QuestionImportService importService;

  public QuestionController(QuestionService questionService, QuestionImportService importService) {
    this.questionService = questionService;
    this.importService = importService;
  }

  @GetMapping
  public PageResponse<QuestionSummary> search(
      @RequestParam(required = false) Long topicId,
      @RequestParam(defaultValue = "false") boolean includeDescendants,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
    return PageResponse.from(
        questionService.search(topicId, includeDescendants, q, pageable), QuestionSummary::from);
  }

  @GetMapping("/{id}")
  public QuestionResponse get(@PathVariable long id) {
    return QuestionResponse.from(questionService.get(id));
  }

  @PostMapping
  public ResponseEntity<QuestionResponse> create(@Valid @RequestBody QuestionRequest request) {
    Question question = questionService.create(request);
    return ResponseEntity.created(URI.create("/api/admin/questions/" + question.getId()))
        .body(QuestionResponse.from(question));
  }

  /** Items are validated and saved one by one; failures are reported, not rolled back together. */
  @PostMapping("/import")
  public ImportResult importQuestions(@RequestBody List<ImportItem> items) {
    return importService.importAll(items);
  }

  @PutMapping("/{id}")
  public QuestionResponse update(
      @PathVariable long id, @Valid @RequestBody QuestionRequest request) {
    return QuestionResponse.from(questionService.update(id, request));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable long id) {
    questionService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
