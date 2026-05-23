package com.edupulse.controller;

import com.edupulse.dto.*;
import com.edupulse.model.*;
import com.edupulse.service.QuizService;
import com.edupulse.service.RoomService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles all STOMP WebSocket messages.
 *
 * Client destinations (prefix /app):
 *   /app/host/create-room   → host creates a room
 *   /app/host/start-game    → host starts the game
 *   /app/host/end-question  → host ends current question early
 *   /app/host/next-question → host advances to next question
 *   /app/host/end-game      → host ends the session
 *   /app/player/join        → player joins a room
 *   /app/player/answer      → player submits an answer
 *
 * Server → Client destinations:
 *   /user/queue/room-created   (private → host)
 *   /user/queue/join-result    (private → player)
 *   /user/queue/answer-ack     (private → player)
 *   /user/queue/errors         (private → any)
 *   /topic/room/{pin}/players  (broadcast → whole room)
 *   /topic/room/{pin}/game     (broadcast → whole room)
 *   /topic/room/{pin}/answers  (broadcast → whole room, handled by RoomService)
 */
@Controller
public class GameSocketController {

    private static final Logger log = LoggerFactory.getLogger(GameSocketController.class);

    private final RoomService roomService;
    private final QuizService quizService;
    private final SimpMessagingTemplate messaging;

    public GameSocketController(RoomService roomService, QuizService quizService,
                                SimpMessagingTemplate messaging) {
        this.roomService = roomService;
        this.quizService = quizService;
        this.messaging = messaging;
    }

    // ── Host: create room ─────────────────────────────────────────────────────

    @MessageMapping("/host/create-room")
    @SendToUser("/queue/room-created")
    public Map<String, Object> createRoom(@Payload CreateRoomRequest req, Principal principal) {
        return quizService.findById(req.quizId())
                .map(quiz -> {
                    Room room = roomService.createRoom(quiz, principal.getName());
                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("pin", room.getPin());
                    res.put("quiz", Map.of(
                            "id", quiz.getId(),
                            "title", quiz.getTitle(),
                            "questionCount", quiz.getQuestions().size()
                    ));
                    log.info("Host {} created room pin={}", principal.getName(), room.getPin());
                    return res;
                })
                .orElseGet(() -> {
                    sendError(principal.getName(), "Quiz '" + req.quizId() + "' no encontrado.");
                    return null;
                });
    }

    // ── Host: start game ──────────────────────────────────────────────────────

    @MessageMapping("/host/start-game")
    public void startGame(@Payload PinRequest req, Principal principal) {
        roomService.findRoom(req.pin())
                .filter(r -> r.getHostSessionId().equals(principal.getName()))
                .ifPresentOrElse(
                        r -> roomService.startGame(req.pin()),
                        () -> sendError(principal.getName(), "Sala no encontrada o sin permisos.")
                );
    }

    // ── Host: end question early ──────────────────────────────────────────────

    @MessageMapping("/host/end-question")
    public void endQuestion(@Payload PinRequest req, Principal principal) {
        roomService.findRoom(req.pin())
                .filter(r -> r.getHostSessionId().equals(principal.getName()))
                .ifPresent(r -> roomService.endQuestion(req.pin()));
    }

    // ── Host: next question ───────────────────────────────────────────────────

    @MessageMapping("/host/next-question")
    public void nextQuestion(@Payload PinRequest req, Principal principal) {
        roomService.findRoom(req.pin())
                .filter(r -> r.getHostSessionId().equals(principal.getName()))
                .ifPresentOrElse(r -> {
                    var question = roomService.nextQuestion(req.pin());
                    if (question.isEmpty()) {
                        // No more questions → end game
                        roomService.endGame(req.pin());
                    }
                }, () -> sendError(principal.getName(), "Sala no encontrada."));
    }

    // ── Host: force end game ──────────────────────────────────────────────────

    @MessageMapping("/host/end-game")
    public void endGame(@Payload PinRequest req, Principal principal) {
        roomService.findRoom(req.pin())
                .filter(r -> r.getHostSessionId().equals(principal.getName()))
                .ifPresent(r -> roomService.endGame(req.pin()));
    }

    // ── Player: join room ─────────────────────────────────────────────────────

    @MessageMapping("/player/join")
    public void joinRoom(@Payload JoinRoomRequest req,
                         Principal principal,
                         SimpMessageHeaderAccessor accessor) {
        String sessionId = principal.getName();
        String pin = req.pin();

        var roomOpt = roomService.findRoom(pin);
        if (roomOpt.isEmpty()) {
            sendToUser(sessionId, "/queue/join-result",
                    Map.of("success", false, "error", "La sala " + pin + " no existe."));
            return;
        }

        Room room = roomOpt.get();
        if (room.getState() != GameState.LOBBY) {
            sendToUser(sessionId, "/queue/join-result",
                    Map.of("success", false, "error", "La partida ya ha comenzado."));
            return;
        }

        roomService.addPlayer(pin, sessionId, req.nickname().trim())
                .ifPresentOrElse(player -> {
                    // Confirm to joining player
                    sendToUser(sessionId, "/queue/join-result", Map.of(
                            "success", true,
                            "player", Map.of("id", player.getId(), "nickname", player.getNickname(), "score", 0),
                            "quizTitle", room.getQuiz().getTitle(),
                            "playerCount", room.getPlayers().size()
                    ));
                    // Notify all (host + others) in the room
                    messaging.convertAndSend("/topic/room/" + pin + "/players", Map.of(
                            "type", "player_joined",
                            "id", player.getId(),
                            "nickname", player.getNickname(),
                            "playerCount", room.getPlayers().size()
                    ));
                    log.info("Player {} joined pin={}", player.getNickname(), pin);
                }, () -> sendToUser(sessionId, "/queue/join-result",
                        Map.of("success", false, "error", "El apodo '" + req.nickname() + "' ya está en uso.")));
    }

    // ── Player: submit answer ─────────────────────────────────────────────────

    @MessageMapping("/player/answer")
    public void submitAnswer(@Payload AnswerRequest req, Principal principal) {
        String sessionId = principal.getName();

        roomService.recordAnswer(req.pin(), sessionId, req.answerIndex())
                .ifPresentOrElse(entry -> {
                    // Private ACK to the answering player
                    sendToUser(sessionId, "/queue/answer-ack", Map.of(
                            "correct", entry.isCorrect(),
                            "points", entry.getPoints(),
                            "totalScore", roomService.findRoom(req.pin())
                                    .map(r -> r.getPlayers().get(sessionId))
                                    .map(Player::getScore)
                                    .orElse(0)
                    ));
                }, () -> log.warn("Ignored answer from {} — already answered or invalid state", sessionId));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void sendError(String sessionId, String message) {
        sendToUser(sessionId, "/queue/errors", Map.of("message", message));
    }

    private void sendToUser(String sessionId, String destination, Object payload) {
        messaging.convertAndSendToUser(sessionId, destination, payload);
    }
}
