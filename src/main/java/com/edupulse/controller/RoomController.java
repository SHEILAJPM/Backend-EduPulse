package com.edupulse.controller;

import com.edupulse.service.QuizService;
import com.edupulse.service.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final QuizService quizService;

    public RoomController(RoomService roomService, QuizService quizService) {
        this.roomService = roomService;
        this.quizService = quizService;
    }

    /** Verify a PIN exists (used by player join screen before connecting via WS). */
    @GetMapping("/{pin}")
    public ResponseEntity<Map<String, Object>> getRoom(@PathVariable String pin) {
        Map<String, Object> snap = roomService.snapshot(pin);
        if (snap == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Sala no encontrada."));
        }
        return ResponseEntity.ok(Map.of("data", snap));
    }

    /** Create a room via HTTP (alternative to WS host:create_room for testing). */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createRoom(@RequestBody Map<String, String> body) {
        String quizId = body.get("quizId");
        return quizService.findById(quizId)
                .map(quiz -> {
                    var room = roomService.createRoom(quiz, "http-host");
                    return ResponseEntity.status(HttpStatus.CREATED)
                            .body(Map.<String, Object>of(
                                    "pin", room.getPin(),
                                    "quizTitle", quiz.getTitle(),
                                    "state", room.getState().name()
                            ));
                })
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Quiz no encontrado.")));
    }
}
