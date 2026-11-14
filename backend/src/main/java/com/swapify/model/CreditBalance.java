package com.swapify.model;

// Encapsulates a student's available and 24-hour pending credit balance.
public class CreditBalance {
    private int userId;
    private int availableBalance;
    private int pendingBalance;

    public CreditBalance() {}

    public CreditBalance(int userId, int availableBalance, int pendingBalance) {
        this.userId = userId;
        this.availableBalance = availableBalance;
        this.pendingBalance = pendingBalance;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getAvailableBalance() {
        return availableBalance;
    }

    public void setAvailableBalance(int availableBalance) {
        this.availableBalance = availableBalance;
    }

    public int getPendingBalance() {
        return pendingBalance;
    }

    public void setPendingBalance(int pendingBalance) {
        this.pendingBalance = pendingBalance;
    }

    public int getTotalBalance() {
        return availableBalance + pendingBalance;
    }
}
