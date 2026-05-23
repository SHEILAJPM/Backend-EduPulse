package com.edupulse.service;

import com.edupulse.model.Question;
import com.edupulse.model.Quiz;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class QuizService {

    private final Map<String, Quiz> store = new ConcurrentHashMap<>();

    public QuizService() {
        seed();
    }

    public List<Quiz> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Quiz> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    public Quiz save(Quiz quiz) {
        if (quiz.getId() == null || quiz.getId().isBlank()) {
            quiz.setId(UUID.randomUUID().toString());
        }
        if (quiz.getCreatedAt() == null) {
            quiz.setCreatedAt(Instant.now().toString());
        }
        store.put(quiz.getId(), quiz);
        return quiz;
    }

    public boolean delete(String id) {
        return store.remove(id) != null;
    }

    private void seed() {
        save(new Quiz("quiz-001", "Fundamentos de Ciencias Naturales", "host-demo", List.of(
            new Question("q1", "¿Cuál es el planeta más grande del sistema solar?",
                List.of("Saturno", "Júpiter", "Neptuno", "Urano"), 1, 20, 1000),
            new Question("q2", "¿Cuántos huesos tiene el cuerpo humano adulto?",
                List.of("206", "212", "198", "224"), 0, 20, 1000),
            new Question("q3", "¿Qué gas producen las plantas durante la fotosíntesis?",
                List.of("CO₂", "Nitrógeno", "Oxígeno", "Hidrógeno"), 2, 15, 1000)
        )));

        save(new Quiz("quiz-002", "Historia Universal – Nivel Básico", "host-demo", List.of(
            new Question("q1", "¿En qué año llegó Cristóbal Colón a América?",
                List.of("1488", "1492", "1500", "1510"), 1, 20, 1000),
            new Question("q2", "¿Quién fue el primer presidente de los Estados Unidos?",
                List.of("Abraham Lincoln", "Thomas Jefferson", "George Washington", "John Adams"), 2, 20, 1000)
        )));

        save(new Quiz("quiz-003", "Matemáticas: Álgebra I", "host-demo", List.of(
            new Question("q1", "Si x + 5 = 12, ¿cuánto vale x?",
                List.of("5", "7", "8", "17"), 1, 15, 1000),
            new Question("q2", "¿Cuál es la derivada de f(x) = x²?",
                List.of("x", "2x", "x²", "2x²"), 1, 20, 1000)
        )));
    }
}
