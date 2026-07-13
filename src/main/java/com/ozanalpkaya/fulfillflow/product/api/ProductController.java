package com.ozanalpkaya.fulfillflow.product.api;

import com.ozanalpkaya.fulfillflow.product.application.CreateVariantCommand;
import com.ozanalpkaya.fulfillflow.product.application.CreatedProduct;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.product.application.ProductDetails;
import com.ozanalpkaya.fulfillflow.product.application.UpdatedProduct;
import com.ozanalpkaya.fulfillflow.product.domain.Product;
import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(
            @Valid @RequestBody CreateProductRequest request
    ) {
        List<CreateVariantCommand> commands = request.variants()
                .stream()
                .map(variant -> new CreateVariantCommand(
                        variant.sku(),
                        variant.name(),
                        variant.price(),
                        variant.currency()
                ))
                .toList();

        CreatedProduct createdProduct = productService.create(
                request.name(),
                request.description(),
                request.brand(),
                commands
        );

        List<ProductVariantResponse> variantResponses =
                createdProduct.variants()
                        .stream()
                        .map(ProductVariantResponse::from)
                        .toList();

        ProductResponse response = ProductResponse.from(
                createdProduct.product(),
                variantResponses
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/{productId}")
    public ProductResponse getById(
            @PathVariable UUID productId
    ) {
        ProductDetails productDetails =
                productService.getById(productId);

        List<ProductVariantResponse> variantResponses =
                productDetails.variants()
                        .stream()
                        .map(ProductVariantResponse::from)
                        .toList();

        return ProductResponse.from(
                productDetails.product(),
                variantResponses
        );
    }

    @GetMapping
    public ProductPageResponse getAll(
            @RequestParam(defaultValue = "0")
            @Min(0)
            int page,

            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int size
    ) {
        Page<Product> productPage = productService.getAll(page, size);

        Page<ProductSummaryResponse> responsePage = productPage.map(
                ProductSummaryResponse::from
        );

        return ProductPageResponse.from(responsePage);
    }

    @PutMapping("/{productId}")
    public ProductResponse update(
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        UpdatedProduct updatedProduct = productService.update(
                productId,
                request.name(),
                request.description(),
                request.brand()
        );

        List<ProductVariantResponse> variantResponses =
                updatedProduct.variants()
                        .stream()
                        .map(ProductVariantResponse::from)
                        .toList();

        return ProductResponse.from(
                updatedProduct.product(),
                variantResponses
        );
    }

    @PatchMapping("/{productId}/activate")
    public ResponseEntity<Void> activate(
            @PathVariable UUID productId
    ) {
        productService.activate(productId);

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{productId}/deactivate")
    public ResponseEntity<Void> deactivate(
            @PathVariable UUID productId
    ) {
        productService.deactivate(productId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{productId}/variants")
    public ResponseEntity<ProductVariantResponse> addVariant(
            @PathVariable UUID productId,
            @Valid @RequestBody CreateProductVariantRequest request
    ) {
        CreateVariantCommand command = new CreateVariantCommand(
                request.sku(),
                request.name(),
                request.price(),
                request.currency()
        );

        ProductVariant variant = productService.addVariant(
                productId,
                command
        );

        ProductVariantResponse response =
                ProductVariantResponse.from(variant);

        URI location = URI.create(
                "/api/products/%s/variants/%s"
                        .formatted(productId, variant.getId())
        );

        return ResponseEntity
                .created(location)
                .body(response);
    }

    @PutMapping("/{productId}/variants/{variantId}")
    public ProductVariantResponse updateVariant(
            @PathVariable UUID productId,
            @PathVariable UUID variantId,
            @Valid @RequestBody UpdateProductVariantRequest request
    ) {
        CreateVariantCommand command = new CreateVariantCommand(
                request.sku(),
                request.name(),
                request.price(),
                request.currency()
        );

        ProductVariant variant = productService.updateVariant(
                productId,
                variantId,
                command
        );

        return ProductVariantResponse.from(variant);
    }

    @PatchMapping("/{productId}/variants/{variantId}/deactivate")
    public ResponseEntity<Void> deactivateVariant(
            @PathVariable UUID productId,
            @PathVariable UUID variantId
    ) {
        productService.deactivateVariant(productId, variantId);

        return ResponseEntity.noContent().build();
    }
}
