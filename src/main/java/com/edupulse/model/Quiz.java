package com.edupulse.model;

import java.time.Instant;
import java.util.List;

public class Quiz {

    private String id;
    private String title;
    private String authorId;
    private List<Question> questions;
    private String createdAt;

    public Quiz() {}

    public Quiz(String id, String title, String authorId, List<Question> questions) {
        this.id = id;
        this.title = title;
        this.authorId = authorId;
        this.questions = questions;
        this.createdAt = Instant.now().toString();
    }

    public String getId()                    { return id; }
    public String getTitle()                 { return title; }
    public String getAuthorId()              { return authorId; }
    public List<Question> getQuestions()     { return questions; }
    public String getCreatedAt()             { return createdAt; }

    public void setId(String id)                          { this.id = id; }
    public void setTitle(String title)                    { this.title = title; }
    public void setAuthorId(String authorId)              { this.authorId = authorId; }
    public void setQuestions(List<Question> questions)    { this.questions = questions; }
    public void setCreatedAt(String createdAt)            { this.createdAt = createdAt; }
}
