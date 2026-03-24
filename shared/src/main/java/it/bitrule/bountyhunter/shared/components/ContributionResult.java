package it.bitrule.bountyhunter.shared.components;

public record ContributionResult(
        int senderTotalAmount,
        int oldTotalAmount,
        int totalAmount
) { }