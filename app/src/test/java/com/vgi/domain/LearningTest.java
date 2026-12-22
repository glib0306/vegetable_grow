package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.learning.Lesson;
import com.vgi.domain.learning.Lessons;

import org.junit.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public class LearningTest {

    @Test
    public void contentIsComplete() {
        Set<String> codes = new HashSet<>();
        Set<Lesson.Exercise> exercises = EnumSet.noneOf(Lesson.Exercise.class);
        for (Lesson l : Lessons.ALL) {
            assertTrue("duplicate code " + l.code, codes.add(l.code));
            assertTrue(l.code, exercises.add(l.exercise));
            assertTrue(l.code, l.sections.length >= 4);
            for (String[] s : l.sections) {
                assertEquals(2, s.length);
                assertFalse(s[0].trim().isEmpty());
                assertTrue(l.code + ": " + s[0], s[1].length() > 80);
            }
            assertEquals(l.code, 4, l.quiz.length);
            for (Lesson.Question q : l.quiz) {
                assertEquals(q.text, 4, q.options.length);
                assertTrue(q.text, q.answer >= 0 && q.answer < q.options.length);
                assertFalse(q.text, q.why.trim().isEmpty());
                assertEquals(q.text, 4, new HashSet<>(java.util.Arrays.asList(q.options)).size());
            }
            assertFalse(l.exerciseText.trim().isEmpty());
        }
        // Every SRS topic of FR-030 has a lesson, and every exercise kind is used once.
        assertEquals(8, Lessons.ALL.size());
        assertEquals(EnumSet.allOf(Lesson.Exercise.class), exercises);
        assertNotNull(Lessons.find("HYDROPONICS"));
        assertNull(Lessons.find("NOPE"));
    }

    @Test
    public void passMark() {
        assertTrue(Lessons.passed(3, 4));
        assertTrue(Lessons.passed(4, 4));
        assertFalse(Lessons.passed(2, 4));
        assertFalse(Lessons.passed(0, 0));
        assertTrue(Lessons.passed(6, 8));
        assertFalse(Lessons.passed(5, 8));
    }

    @Test
    public void answersAreNotAllInOnePosition() {
        // Guards against a quiz that can be passed by always picking the same option.
        int[] at = new int[4];
        for (Lesson l : Lessons.ALL) for (Lesson.Question q : l.quiz) at[q.answer]++;
        for (int n : at) assertTrue(n < 0.6 * Lessons.ALL.size() * 4);
    }
}
