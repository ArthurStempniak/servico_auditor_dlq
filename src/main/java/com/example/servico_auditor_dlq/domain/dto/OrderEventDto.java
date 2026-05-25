package com.example.servico_auditor_dlq.domain.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderEventDto {

    private String zipCode;
    private Integer customerId;
    private List<OrderItemDto> orderItems;
    private String origin;
    private String occurredAt;
}
