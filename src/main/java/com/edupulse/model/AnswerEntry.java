package com.edupulse.model;

public class AnswerEntry {

    private String playerId;
    private String nickname;
    private int questionIndex;
    private int answerIndex;
    private boolean correct;
    private int points;
    private long elapsedMs;

    public AnswerEntry(String playerId, String nickname, int questionIndex,
                       int answerIndex, boolean correct, int points, long elapsedMs) {
        this.playerId = playerId;
        this.nickname = nickname;
        this.questionIndex = questionIndex;
        this.answerIndex = answerIndex;
        this.correct = correct;
        this.points = points;
        this.elapsedMs = elapsedMs;
    }

    public String getPlayerId()    { return playerId; }
    public String getNickname()    { return nickname; }
    public int getQuestionIndex()  { return questionIndex; }
    public int getAnswerIndex()    { return answerIndex; }
    public boolean isCorrect()     { return correct; }
    public int getPoints()         { return points; }
    public long getElapsedMs()     { return elapsedMs; }
}
