package com.edupulse.model;

public class Player {

    private String id;
    private String sessionId;   // STOMP/WebSocket session ID
    private String nickname;
    private int score;
    private int rank;

    public Player() {}

    public Player(String id, String sessionId, String nickname) {
        this.id = id;
        this.sessionId = sessionId;
        this.nickname = nickname;
        this.score = 0;
        this.rank = 0;
    }

    public String getId()         { return id; }
    public String getSessionId()  { return sessionId; }
    public String getNickname()   { return nickname; }
    public int getScore()         { return score; }
    public int getRank()          { return rank; }

    public void setId(String id)               { this.id = id; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public void setNickname(String nickname)   { this.nickname = nickname; }
    public void setScore(int score)            { this.score = score; }
    public void setRank(int rank)              { this.rank = rank; }

    public void addScore(int points) { this.score += points; }
}
