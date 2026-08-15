package com.ozanalpkaya.fulfillflow.order.api;

import org.springframework.data.domain.Page;

import java.util.List;

public record OrderPageResponse(
        List<OrderSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static OrderPageResponse from(Page<OrderSummaryResponse> orderPage) {
        return new OrderPageResponse(
                orderPage.getContent(),
                orderPage.getNumber(),
                orderPage.getSize(),
                orderPage.getTotalElements(),
                orderPage.getTotalPages(),
                orderPage.isFirst(),
                orderPage.isLast()
        );
    }
}
