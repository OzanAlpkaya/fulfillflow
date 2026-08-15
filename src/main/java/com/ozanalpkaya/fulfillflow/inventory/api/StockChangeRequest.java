package com.ozanalpkaya.fulfillflow.inventory.api;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StockChangeRequest(

        @Positive
        int quantity,

        @Size(max = 100)
        String reference,

        @Size(max = 255)
        String note

) {
}
