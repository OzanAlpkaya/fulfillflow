package com.ozanalpkaya.fulfillflow.order.api;

import jakarta.validation.constraints.Size;

public record CancelOrderRequest(

        @Size(max = 255)
        String reason

) {
}
