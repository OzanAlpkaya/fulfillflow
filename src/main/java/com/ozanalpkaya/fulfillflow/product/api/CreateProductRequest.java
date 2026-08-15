package com.ozanalpkaya.fulfillflow.product.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateProductRequest(

        @NotBlank
        @Size(max = 200)
        String name,

        @Size(max = 5000)
        String description,

        @Size(max = 100)
        String brand,

        @NotEmpty
        @Size(max = 100)
        List<@Valid CreateProductVariantRequest> variants

) {
}
