package com.example.servico_auditor_dlq.service;

import com.example.servico_auditor_dlq.domain.dto.OrderEventDto;
import com.example.servico_auditor_dlq.domain.dto.OrderItemDto;
import com.example.servico_auditor_dlq.domain.entity.DlqAuditRecord;
import com.example.servico_auditor_dlq.domain.enums.AuditStatus;
import com.example.servico_auditor_dlq.domain.enums.Severity;
import com.example.servico_auditor_dlq.repository.DlqAuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DlqAuditService {

    private final DlqAuditRepository repository;

    @Transactional
    public void registrar(String rawPayload, String nomeFila, OrderEventDto evento) {
        Severity severidade = calcularSeveridade(evento.getOrderItems());

        DlqAuditRecord registro = DlqAuditRecord.builder()
                .idErro(UUID.randomUUID())
                .nomeFila(nomeFila)
                .payload(rawPayload)
                .dataHora(Instant.now())
                .situacao(AuditStatus.PENDENTE_ANALISE)
                .severidade(severidade)
                .build();

        repository.save(registro);

        log.info("Registro de auditoria salvo | idErro={} | nomeFila={} | severidade={}",
                registro.getIdErro(), registro.getNomeFila(), registro.getSeveridade());
    }

    /**
     * Triagem de severidade baseada na quantidade total de itens do pedido.
     * > 100 itens      → ALTA
     * 50 a 100 itens   → MEDIA
     * < 50 itens       → BAIXA
     */
    private Severity calcularSeveridade(List<OrderItemDto> itens) {
        int totalItens = itens.stream()
                .mapToInt(OrderItemDto::getAmount)
                .sum();

        log.debug("Total de itens no pedido: {}", totalItens);

        if (totalItens > 100) {
            return Severity.ALTA;
        } else if (totalItens >= 50) {
            return Severity.MEDIA;
        } else {
            return Severity.BAIXA;
        }
    }
}
