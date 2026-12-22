package com.vgi.domain.learning;

/** FR-030 one lesson: reading sections, a short quiz, and a practical exercise done in the app. */
public class Lesson {

    public static class Question {
        public final String text;
        public final String[] options;
        public final int answer;
        public final String why;

        public Question(String text, String[] options, int answer, String why) {
            this.text = text;
            this.options = options;
            this.answer = answer;
            this.why = why;
        }
    }

    /** Which records show that the exercise was done; checked against the farm's real data. */
    public enum Exercise {
        PLANT_BATCH, OBSERVATION, SOIL_TEST, FERTILIZER_APPLIED, WATERING, RESERVOIR_EVENT, SCOUTING, HARVEST
    }

    public final String code;
    public final String title;
    public final String topic;
    public final int minutes;
    /** Pairs of heading and text. */
    public final String[][] sections;
    public final Question[] quiz;
    public final Exercise exercise;
    public final String exerciseText;

    public Lesson(String code, String title, String topic, int minutes, String[][] sections, Question[] quiz,
                  Exercise exercise, String exerciseText) {
        this.code = code;
        this.title = title;
        this.topic = topic;
        this.minutes = minutes;
        this.sections = sections;
        this.quiz = quiz;
        this.exercise = exercise;
        this.exerciseText = exerciseText;
    }
}
