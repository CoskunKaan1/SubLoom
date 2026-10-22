package com.subguard.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Kurumsal denetim izi (Audit Log) kaydını temsil eden model.
 * Hangi çalışma alanında, ne zaman, hangi kayıt üzerinde ne işlem yapıldığını saklar.
 */
public class AuditLogEntry {

    private final String id;
    private final String workspaceId;
    private final String actionType;
    private final String targetEntity;
    private final String details;
    private final String timestamp;

    public AuditLogEntry(String id,
                         String workspaceId,
                         String actionType,
                         String targetEntity,
                         String details,
                         String timestamp) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id.trim();
        this.workspaceId = (workspaceId == null || workspaceId.isBlank()) ? "default" : workspaceId.trim();
        this.actionType = (actionType == null || actionType.isBlank()) ? "ISLEM" : actionType.trim();
        this.targetEntity = (targetEntity == null || targetEntity.isBlank()) ? "-" : targetEntity.trim();
        this.details = details == null ? "" : details.trim();
        this.timestamp = (timestamp == null || timestamp.isBlank()) ? LocalDateTime.now().toString() : timestamp.trim();
    }

    public AuditLogEntry(String workspaceId,
                         String actionType,
                         String targetEntity,
                         String details) {
        this(UUID.randomUUID().toString(), workspaceId, actionType, targetEntity, details, LocalDateTime.now().toString());
    }

    public String getId() {
        return id;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getActionType() {
        return actionType;
    }

    public String getTargetEntity() {
        return targetEntity;
    }

    public String getTargetName() {
        return targetEntity;
    }

    public String getDetails() {
        return details;
    }

    public String getTimestamp() {
        return timestamp;
    }
}
