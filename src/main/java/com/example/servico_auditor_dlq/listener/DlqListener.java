package com.example.servico_auditor_dlq.listener;

import com.example.servico_auditor_dlq.domain.dto.OrderEventDto;
import com.example.servico_auditor_dlq.service.DlqAuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DlqListener {

    private final DlqAuditService auditService;
    private final ObjectMapper objectMapper;

    @Value("${aws.sqs.original-queue-name}")
    private String originalQueueName;

    /**
     * Escuta a DLQ e delega o processamento para a camada de servico.
     *
     * O @SqsListener usa acknowledgement ON_SUCCESS por padrao:
     * a mensagem so e removida da fila se o metodo retornar sem excecao.
     * Se o salvamento no banco falhar, a excecao propaga e a mensagem
     * permanece na DLQ para nova tentativa.
     */
    @SqsListener(value = "${aws.sqs.dlq-name}")
    public void consumir(String payload) throws Exception {
        log.info("=== Mensagem recebida da DLQ ===");
        log.info("Payload: {}", payload);

        OrderEventDto evento = objectMapper.readValue(payload, OrderEventDto.class);

        auditService.registrar(payload, originalQueueName, evento);

        log.info("=== Mensagem processada e removida da DLQ com sucesso ===");
    }
}
