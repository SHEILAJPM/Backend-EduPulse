package com.edupulse.model;

import java.util.List;

public class Question {

    private String id;
    private String text;
    private List<String> answers;
    private int correctIndex;
    private int timeLimit;
    private int points;

    public Question() {}

    public Question(String id, String text, List<String> answers, int correctIndex, int timeLimit, int points) {
        this.id = id;
        this.text = text;
        this.answers = answers;
        this.correctIndex = correctIndex;
        this.timeLimit = timeLimit;
        this.points = points;
    }

    public String getId()             { return id; }
    public String getText()           { return text; }
    public List<String> getAnswers()  { return answers; }
    public int getCorrectIndex()      { return correctIndex; }
    public int getTimeLimit()         { return timeLimit; }
    public int getPoints()            { return points; }

    public void setId(String id)                   { this.id = id; }
    public void setText(String text)               { this.text = text; }
    public void setAnswers(List<String> answers)   { this.answers = answers; }
    public void setCorrectIndex(int correctIndex)  { this.correctIndex = correctIndex; }
    public void setTimeLimit(int timeLimit)        { this.timeLimit = timeLimit; }
    public void setPoints(int points)              { this.points = points; }
}
