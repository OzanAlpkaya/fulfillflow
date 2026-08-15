package com.ozanalpkaya.fulfillflow.product.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProductRequest(

        @NotBlank
        @Size(max = 200)
        String name,

        @Size(max = 5000)
        String description,

        @Size(max = 100)
        String brand

) {
}
