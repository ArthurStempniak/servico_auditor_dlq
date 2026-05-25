package com.example.servico_auditor_dlq.domain.entity;

import com.example.servico_auditor_dlq.domain.enums.AuditStatus;
import com.example.servico_auditor_dlq.domain.enums.Severity;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "registro_auditoria_dlq")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DlqAuditRecord {

    @Id
    @Column(name = "id_erro", updatable = false, nullable = false)
    private UUID idErro;

    @Column(name = "nome_fila", nullable = false)
    private String nomeFila;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao", nullable = false)
    private AuditStatus situacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "severidade", nullable = false)
    private Severity severidade;
}
