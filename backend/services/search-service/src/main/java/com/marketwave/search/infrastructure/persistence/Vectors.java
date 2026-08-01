package com.marketwave.search.infrastructure.persistence;

/** pgvector's text form, '[0.1,0.2,...]', for binding a vector as a parameter. */
final class Vectors {

    private Vectors() {
    }

    static String literal(float[] vector) {
        StringBuilder text = new StringBuilder(vector.length * 10).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(vector[i]);
        }
        return text.append(']').toString();
    }
}
