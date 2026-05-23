package com.edupulse.service;

import com.edupulse.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;

@Service
public class RoomService {

    private static final Logger log = LoggerFactory.getLogger(RoomService.class);

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4);
    private final Map<String, ScheduledFuture<?>> timers = new ConcurrentHashMap<>();

    private final SimpMessagingTemplate messaging;

    public RoomService(@Lazy SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    // ── Room lifecycle ────────────────────────────────────────────────────────

    public Room createRoom(Quiz quiz, String hostSessionId) {
        String pin = generatePin();
        Room room = new Room(pin, quiz.getId(), quiz, hostSessionId);
        rooms.put(pin, room);
        log.info("Room created pin={} quiz={}", pin, quiz.getTitle());
        return room;
    }

    public Optional<Room> findRoom(String pin) {
        return Optional.ofNullable(rooms.get(pin));
    }

    public void deleteRoom(String pin) {
        cancelTimer(pin);
        rooms.remove(pin);
        log.info("Room deleted pin={}", pin);
    }

    // ── Player management ─────────────────────────────────────────────────────

    public Optional<Player> addPlayer(String pin, String sessionId, String nickname) {
        Room room = rooms.get(pin);
        if (room == null || room.getState() != GameState.LOBBY) return Optional.empty();

        boolean taken = room.getPlayers().values().stream()
                .anyMatch(p -> p.getNickname().equalsIgnoreCase(nickname));
        if (taken) return Optional.empty();

        Player player = new Player(UUID.randomUUID().toString(), sessionId, nickname);
        room.getPlayers().put(sessionId, player);
        return Optional.of(player);
    }

    public void removePlayer(String pin, String sessionId) {
        Room room = rooms.get(pin);
        if (room != null) room.getPlayers().remove(sessionId);
    }

    // ── Game flow (state machine) ─────────────────────────────────────────────

    public Optional<Question> startGame(String pin) {
        Room room = rooms.get(pin);
        if (room == null || room.getState() != GameState.LOBBY) return Optional.empty();
        return advanceToQuestion(room, 0);
    }

    public Optional<Question> nextQuestion(String pin) {
        Room room = rooms.get(pin);
        if (room == null) return Optional.empty();
        int next = room.getCurrentQuestionIndex() + 1;
        if (next >= room.getQuiz().getQuestions().size()) return Optional.empty();
        return advanceToQuestion(room, next);
    }

    /** Ends the current question, computes reveal data, broadcasts to room. */
    public void endQuestion(String pin) {
        Room room = rooms.get(pin);
        if (room == null || room.getState() != GameState.QUESTION) return;

        cancelTimer(pin);
        room.setState(GameState.REVEAL);
        Question q = room.currentQuestion();
        if (q == null) return;

        int[] counts = room.getAnswerCounts();
        List<Map<String, Object>> leaderboard = getLeaderboard(room, 5);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "question_ended");
        payload.put("correctIndex", q.getCorrectIndex());
        payload.put("answerCounts", counts);
        payload.put("leaderboard", leaderboard);
        payload.put("isLastQuestion", room.isLastQuestion());

        messaging.convertAndSend("/topic/room/" + pin + "/game", payload);
        log.info("Question ended pin={} q={}", pin, room.getCurrentQuestionIndex());
    }

    public Optional<AnswerEntry> recordAnswer(String pin, String sessionId, int answerIndex) {
        Room room = rooms.get(pin);
        if (room == null || room.getState() != GameState.QUESTION) return Optional.empty();

        Player player = room.getPlayers().get(sessionId);
        if (player == null) return Optional.empty();
        if (room.hasAnswered(player.getId())) return Optional.empty();

        Question q = room.currentQuestion();
        long elapsedMs = System.currentTimeMillis() - room.getQuestionStartedAt();
        boolean correct = answerIndex == q.getCorrectIndex();
        int points = correct ? calcPoints(q.getPoints(), q.getTimeLimit(), elapsedMs) : 0;

        player.addScore(points);

        AnswerEntry entry = new AnswerEntry(
                player.getId(), player.getNickname(),
                room.getCurrentQuestionIndex(), answerIndex, correct, points, elapsedMs);
        room.getAnswerLog().add(entry);

        // Notify host of updated answer progress
        int totalAnswers = (int) room.getAnswerLog().stream()
                .filter(a -> a.getQuestionIndex() == room.getCurrentQuestionIndex())
                .count();
        Map<String, Object> progress = Map.of(
                "totalAnswers", totalAnswers,
                "totalPlayers", room.getPlayers().size(),
                "answerCounts", room.getAnswerCounts()
        );
        messaging.convertAndSend("/topic/room/" + pin + "/answers", progress);

        return Optional.of(entry);
    }

    public void endGame(String pin) {
        Room room = rooms.get(pin);
        if (room == null) return;
        cancelTimer(pin);
        room.setState(GameState.ENDED);

        List<Map<String, Object>> leaderboard = getLeaderboard(room, 10);
        messaging.convertAndSend("/topic/room/" + pin + "/game",
                Map.of("type", "game_ended", "leaderboard", leaderboard));
        deleteRoom(pin);
    }

    // ── Leaderboard ───────────────────────────────────────────────────────────

    public List<Map<String, Object>> getLeaderboard(String pin, int top) {
        Room room = rooms.get(pin);
        if (room == null) return List.of();
        return getLeaderboard(room, top);
    }

    // ── Snapshot (for REST) ───────────────────────────────────────────────────

    public Map<String, Object> snapshot(String pin) {
        Room room = rooms.get(pin);
        if (room == null) return null;
        return Map.of(
                "pin", room.getPin(),
                "quizTitle", room.getQuiz().getTitle(),
                "state", room.getState().name(),
                "playerCount", room.getPlayers().size()
        );
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private Optional<Question> advanceToQuestion(Room room, int index) {
        room.setCurrentQuestionIndex(index);
        room.setState(GameState.QUESTION);
        room.setQuestionStartedAt(System.currentTimeMillis());

        Question q = room.currentQuestion();
        Map<String, Object> payload = buildQuestionPayload(q, index, room.getQuiz().getQuestions().size());
        messaging.convertAndSend("/topic/room/" + room.getPin() + "/game", payload);

        scheduleTimer(room.getPin(), q.getTimeLimit());
        log.info("Question started pin={} idx={}", room.getPin(), index);
        return Optional.of(q);
    }

    private Map<String, Object> buildQuestionPayload(Question q, int index, int total) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "question_started");
        p.put("index", index);
        p.put("total", total);
        p.put("text", q.getText());
        p.put("answers", q.getAnswers());
        p.put("timeLimit", q.getTimeLimit());
        p.put("points", q.getPoints());
        return p;
    }

    private List<Map<String, Object>> getLeaderboard(Room room, int top) {
        List<Player> sorted = new ArrayList<>(room.getPlayers().values());
        sorted.sort(Comparator.comparingInt(Player::getScore).reversed());

        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < Math.min(sorted.size(), top); i++) {
            Player p = sorted.get(i);
            p.setRank(i + 1);
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", p.getId());
            entry.put("nickname", p.getNickname());
            entry.put("score", p.getScore());
            entry.put("rank", i + 1);
            result.add(entry);
        }
        return result;
    }

    private void scheduleTimer(String pin, int timeLimit) {
        cancelTimer(pin);
        ScheduledFuture<?> future = scheduler.schedule(
                () -> endQuestion(pin), timeLimit, TimeUnit.SECONDS);
        timers.put(pin, future);
    }

    private void cancelTimer(String pin) {
        ScheduledFuture<?> f = timers.remove(pin);
        if (f != null) f.cancel(false);
    }

    private int calcPoints(int base, int timeLimit, long elapsedMs) {
        double ratio = Math.max(0.0, 1.0 - (elapsedMs / 1000.0) / timeLimit);
        return (int) Math.round(base * (0.5 + 0.5 * ratio));
    }

    private String generatePin() {
        Random rnd = new Random();
        String pin;
        do {
            pin = String.format("%06d", rnd.nextInt(1_000_000));
        } while (rooms.containsKey(pin));
        return pin;
    }
}
