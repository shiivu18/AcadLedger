package com.acadledger.domain.enums;

public enum Grade {
    O("O", 10),
    A_PLUS("A+", 9),
    A("A", 8),
    B_PLUS("B+", 7),
    B("B", 6),
    C("C", 5),
    P("P", 4),
    F("F", 0);

    private final String symbol;
    private final int points;

    Grade(String symbol, int points) {
        this.symbol = symbol;
        this.points = points;
    }

    public String getSymbol() {
        return symbol;
    }

    public int getPoints() {
        return points;
    }
}
