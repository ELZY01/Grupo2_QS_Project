package com.studymatch.model;

import java.util.Locale;

/** Os dois chats de cada grupo (Issue #138). */
public enum ChatChannel {

    /** O grupo e o docente da UC; o docente decide se os alunos podem escrever. */
    TEACHER,

    /** Só os alunos do grupo. */
    STUDENTS;

    /** "teacher" / "students" no URL. */
    public static ChatChannel fromPath(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Chat desconhecido.");
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "teacher" -> TEACHER;
            case "students" -> STUDENTS;
            default -> throw new IllegalArgumentException("Chat desconhecido: " + value + ".");
        };
    }
}
