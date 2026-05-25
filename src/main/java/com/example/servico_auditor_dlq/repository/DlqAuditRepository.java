package com.example.servico_auditor_dlq.repository;

import com.example.servico_auditor_dlq.domain.entity.DlqAuditRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface DlqAuditRepository extends JpaRepository<DlqAuditRecord, UUID> {
}
