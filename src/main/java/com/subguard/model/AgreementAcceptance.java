package com.subguard.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Kullanıcının kabul ettiği sözleşme sürümünü, onay tarihini ve zorunluluk durumunu
 * denetlenebilir biçimde saklayan kayıt modeli.
 */
public class AgreementAcceptance {
    private final String id;
    private final String accountId;
    private final String contractCode;
    private final String contractTitle;
    private final String contractVersion;
    private final String acceptedAt;
    private final boolean mandatory;
    private final boolean accepted;

    public AgreementAcceptance(String accountId, String contractCode, String contractVersion, boolean accepted) {
        this(UUID.randomUUID().toString().substring(0, 12),
                accountId == null ? "pending" : accountId,
                contractCode,
                com.subguard.service.LegalContractService.getContract(contractCode).title(),
                contractVersion,
                LocalDateTime.now().toString(),
                com.subguard.service.LegalContractService.getContract(contractCode).mandatory(),
                accepted);
    }

    public AgreementAcceptance(String accountId, String contractCode, String contractTitle,
                               String contractVersion, boolean mandatory, boolean accepted) {
        this(UUID.randomUUID().toString().substring(0, 12),
                accountId == null ? "pending" : accountId,
                contractCode, contractTitle, contractVersion,
                LocalDateTime.now().toString(), mandatory, accepted);
    }

    public AgreementAcceptance(String id, String accountId, String contractCode, String contractTitle,
                               String contractVersion, String acceptedAt, boolean mandatory, boolean accepted) {
        this.id = Objects.requireNonNull(id);
        this.accountId = accountId == null ? "pending" : accountId;
        this.contractCode = Objects.requireNonNull(contractCode);
        this.contractTitle = Objects.requireNonNull(contractTitle);
        this.contractVersion = Objects.requireNonNull(contractVersion);
        this.acceptedAt = Objects.requireNonNull(acceptedAt);
        this.mandatory = mandatory;
        this.accepted = accepted;
    }

    public String getId() {
        return id;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getContractCode() {
        return contractCode;
    }

    public String getContractTitle() {
        return contractTitle;
    }

    public String getContractVersion() {
        return contractVersion;
    }

    public String getAcceptedAt() {
        return acceptedAt;
    }

    public boolean isMandatory() {
        return mandatory;
    }

    public boolean isAccepted() {
        return accepted;
    }
}
