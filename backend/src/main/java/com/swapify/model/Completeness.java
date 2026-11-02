package com.swapify.model;

import java.util.ArrayList;
import java.util.List;

// Model class representing a user's profile completeness percentage and guidance hint.
public class Completeness {

    private int percentage;
    private String hint;
    private List<String> missingSteps;

    // Default constructor
    public Completeness() {
        this.missingSteps = new ArrayList<>();
    }

    // Parametrized constructor
    public Completeness(int percentage, String hint, List<String> missingSteps) {
        this.percentage = percentage;
        this.hint = hint;
        this.missingSteps = missingSteps != null ? missingSteps : new ArrayList<>();
    }

    public int getPercentage() {
        return percentage;
    }

    public void setPercentage(int percentage) {
        this.percentage = percentage;
    }

    public String getHint() {
        return hint;
    }

    public void setHint(String hint) {
        this.hint = hint;
    }

    public List<String> getMissingSteps() {
        return missingSteps;
    }

    public void setMissingSteps(List<String> missingSteps) {
        this.missingSteps = missingSteps;
    }
}
