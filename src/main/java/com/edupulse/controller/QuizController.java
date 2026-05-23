package com.edupulse.controller;

import com.edupulse.model.Quiz;
import com.edupulse.service.QuizService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listAll() {
        List<Map<String, Object>> summaries = quizService.findAll().stream()
                .map(q -> Map.<String, Object>of(
                        "id", q.getId(),
                        "title", q.getTitle(),
                        "authorId", q.getAuthorId() != null ? q.getAuthorId() : "",
                        "createdAt", q.getCreatedAt() != null ? q.getCreatedAt() : "",
                        "questionCount", q.getQuestions().size()
                )).toList();
        return ResponseEntity.ok(Map.of("data", summaries));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getOne(@PathVariable String id) {
        return quizService.findById(id)
                .map(q -> ResponseEntity.ok(Map.<String, Object>of("data", q)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Quiz no encontrado.")));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Quiz quiz) {
        if (quiz.getTitle() == null || quiz.getTitle().isBlank()
                || quiz.getQuestions() == null || quiz.getQuestions().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Se requiere title y al menos una pregunta."));
        }
        Quiz saved = quizService.save(quiz);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("data", saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable String id, @RequestBody Quiz quiz) {
        quiz.setId(id);
        return quizService.findById(id)
                .map(existing -> {
                    Quiz saved = quizService.save(quiz);
                    return ResponseEntity.ok(Map.<String, Object>of("data", saved));
                })
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Quiz no encontrado.")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        return quizService.delete(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
