package com.edupulse.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Room {

    private String pin;
    private String quizId;
    private Quiz quiz;
    private String hostSessionId;
    private GameState state;
    private int currentQuestionIndex;
    private long questionStartedAt;

    // sessionId → Player
    private final Map<String, Player> players = new LinkedHashMap<>();
    private final List<AnswerEntry> answerLog = new ArrayList<>();

    public Room() {}

    public Room(String pin, String quizId, Quiz quiz, String hostSessionId) {
        this.pin = pin;
        this.quizId = quizId;
        this.quiz = quiz;
        this.hostSessionId = hostSessionId;
        this.state = GameState.LOBBY;
        this.currentQuestionIndex = -1;
    }

    // ── Getters ──────────────────────────────────────────────────────────────
    public String getPin()                    { return pin; }
    public String getQuizId()                 { return quizId; }
    public Quiz getQuiz()                     { return quiz; }
    public String getHostSessionId()          { return hostSessionId; }
    public GameState getState()               { return state; }
    public int getCurrentQuestionIndex()      { return currentQuestionIndex; }
    public long getQuestionStartedAt()        { return questionStartedAt; }
    public Map<String, Player> getPlayers()   { return players; }
    public List<AnswerEntry> getAnswerLog()   { return answerLog; }

    // ── Setters ──────────────────────────────────────────────────────────────
    public void setPin(String pin)                              { this.pin = pin; }
    public void setQuizId(String quizId)                       { this.quizId = quizId; }
    public void setQuiz(Quiz quiz)                             { this.quiz = quiz; }
    public void setHostSessionId(String hostSessionId)         { this.hostSessionId = hostSessionId; }
    public void setState(GameState state)                      { this.state = state; }
    public void setCurrentQuestionIndex(int idx)               { this.currentQuestionIndex = idx; }
    public void setQuestionStartedAt(long questionStartedAt)   { this.questionStartedAt = questionStartedAt; }

    // ── Helpers ───────────────────────────────────────────────────────────────
    public Question currentQuestion() {
        if (currentQuestionIndex < 0 || currentQuestionIndex >= quiz.getQuestions().size()) return null;
        return quiz.getQuestions().get(currentQuestionIndex);
    }

    public boolean isLastQuestion() {
        return currentQuestionIndex >= quiz.getQuestions().size() - 1;
    }

    public boolean hasAnswered(String playerId) {
        return answerLog.stream()
                .anyMatch(a -> a.getPlayerId().equals(playerId) && a.getQuestionIndex() == currentQuestionIndex);
    }

    public int[] getAnswerCounts() {
        Question q = currentQuestion();
        if (q == null) return new int[0];
        int[] counts = new int[q.getAnswers().size()];
        answerLog.stream()
                .filter(a -> a.getQuestionIndex() == currentQuestionIndex)
                .forEach(a -> counts[a.getAnswerIndex()]++);
        return counts;
    }
}
