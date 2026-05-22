package com.talentflow.core.entity.enums;

public enum Recommendation {

    STRONGLY_RECOMMEND("Strongly Recommend — proceed to offer"),
    RECOMMEND("Recommend — proceed to final round"),
    CONDITIONAL("Conditional — further assessment needed"),
    DO_NOT_RECOMMEND("Do Not Recommend");

    private final String label;

    Recommendation(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
