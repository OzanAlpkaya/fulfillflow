package com.ozanalpkaya.fulfillflow.product.application;

import com.ozanalpkaya.fulfillflow.product.domain.Product;
import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;
import com.ozanalpkaya.fulfillflow.product.exception.DuplicateSkuInRequestException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductSkuAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductNotFoundException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductHasNoActiveVariantException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;
import com.ozanalpkaya.fulfillflow.product.persistence.ProductRepository;
import com.ozanalpkaya.fulfillflow.product.persistence.ProductVariantRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;

    public ProductService(
            ProductRepository productRepository,
            ProductVariantRepository productVariantRepository
    ) {
        this.productRepository = productRepository;
        this.productVariantRepository = productVariantRepository;
    }

    @Transactional
    public CreatedProduct create(
            String name,
            String description,
            String brand,
            List<CreateVariantCommand> variantCommands
    ) {
        validateUniqueSkusInRequest(variantCommands);
        validateSkusDoNotExist(variantCommands);

        Product product = Product.create(
                name.trim(),
                normalizeOptional(description),
                normalizeOptional(brand)
        );

        Product savedProduct = productRepository.save(product);

        List<ProductVariant> variants = variantCommands.stream()
                .map(command -> ProductVariant.create(
                        savedProduct,
                        normalizeSku(command.sku()),
                        command.name().trim(),
                        command.price(),
                        normalizeCurrency(command.currency())
                ))
                .toList();

        List<ProductVariant> savedVariants =
                productVariantRepository.saveAll(variants);

        return new CreatedProduct(
                savedProduct,
                List.copyOf(savedVariants)
        );
    }

    @Transactional(readOnly = true)
    public ProductDetails getById(UUID productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        List<ProductVariant> variants =
                productVariantRepository
                        .findAllByProductIdOrderByCreatedAtAsc(productId);

        return new ProductDetails(
                product,
                List.copyOf(variants)
        );
    }

    @Transactional(readOnly = true)
    public Page<Product> getAll(int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        return productRepository.findAll(pageRequest);
    }

    /**
     * Read model for other modules — they must not use
     * {@code ProductVariantRepository} directly.
     */
    @Transactional(readOnly = true)
    public Optional<ProductVariantSummary> findVariantSummaryById(
            UUID variantId
    ) {
        return productVariantRepository.findById(variantId)
                .map(ProductVariantSummary::from);
    }

    @Transactional
    public UpdatedProduct update(
            UUID productId,
            String name,
            String description,
            String brand
    ) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(productId)
                );

        product.updateDetails(
                name.trim(),
                normalizeOptional(description),
                normalizeOptional(brand)
        );

        List<ProductVariant> variants =
                productVariantRepository
                        .findAllByProductIdOrderByCreatedAtAsc(productId);

        return new UpdatedProduct(
                product,
                List.copyOf(variants)
        );
    }

    @Transactional
    public void activate(UUID productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(productId)
                );

        boolean hasActiveVariant =
                productVariantRepository
                        .existsByProductIdAndActiveTrue(productId);

        if (!hasActiveVariant) {
            throw new ProductHasNoActiveVariantException(productId);
        }

        product.activate();
    }

    @Transactional
    public void deactivate(UUID productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(productId)
                );

        product.deactivate();
    }

    @Transactional
    public ProductVariant addVariant(
            UUID productId,
            CreateVariantCommand command
    ) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(productId)
                );

        String normalizedSku = normalizeSku(command.sku());

        if (productVariantRepository.existsBySku(normalizedSku)) {
            throw new ProductSkuAlreadyExistsException(normalizedSku);
        }

        ProductVariant variant = ProductVariant.create(
                product,
                normalizedSku,
                command.name().trim(),
                command.price(),
                normalizeCurrency(command.currency())
        );

        return productVariantRepository.saveAndFlush(variant);
    }

    @Transactional
    public ProductVariant updateVariant(
            UUID productId,
            UUID variantId,
            CreateVariantCommand command
    ) {
        ProductVariant variant = getVariant(productId, variantId);

        String normalizedSku = normalizeSku(command.sku());

        productVariantRepository.findBySku(normalizedSku)
                .filter(existingVariant ->
                        !existingVariant.getId().equals(variantId)
                )
                .ifPresent(existingVariant -> {
                    throw new ProductSkuAlreadyExistsException(
                            normalizedSku
                    );
                });

        variant.updateDetails(
                normalizedSku,
                command.name().trim(),
                command.price(),
                normalizeCurrency(command.currency())
        );

        return variant;
    }

    @Transactional
    public void deactivateVariant(
            UUID productId,
            UUID variantId
    ) {
        ProductVariant variant = getVariant(productId, variantId);

        variant.deactivate();
    }

    private void validateUniqueSkusInRequest(
            List<CreateVariantCommand> commands
    ) {
        Set<String> seenSkus = new HashSet<>();

        for (CreateVariantCommand command : commands) {
            String normalizedSku = normalizeSku(command.sku());

            if (!seenSkus.add(normalizedSku)) {
                throw new DuplicateSkuInRequestException(normalizedSku);
            }
        }
    }

    private void validateSkusDoNotExist(
            List<CreateVariantCommand> commands
    ) {
        Set<String> requestedSkus = commands.stream()
                .map(CreateVariantCommand::sku)
                .map(this::normalizeSku)
                .collect(java.util.stream.Collectors.toSet());

        List<ProductVariant> existingVariants =
                productVariantRepository.findAllBySkuIn(requestedSkus);

        if (!existingVariants.isEmpty()) {
            throw new ProductSkuAlreadyExistsException(
                    existingVariants.getFirst().getSku()
            );
        }
    }

    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeCurrency(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private ProductVariant getVariant(
            UUID productId,
            UUID variantId
    ) {
        return productVariantRepository
                .findByIdAndProductId(variantId, productId)
                .orElseThrow(() ->
                        new ProductVariantNotFoundException(
                                productId,
                                variantId
                        )
                );
    }
}
