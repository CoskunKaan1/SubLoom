package com.subguard.model;

import com.subguard.interfaces.Billable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Düzenli tekrarlanan abonelikleri temsil eden soyut alt sınıf (Abstract Subclass).
 * İptal planlama, yenileme/iptal hatırlatıcıları, kurumsal sözleşme yenileme ihbar süresi
 * (contractNoticeDays), şirket lisans koltuk takibi ve atanmış çalışan e-postaları
 * (assignedMembers / Offboarding) yönetimini destekler.
 */
public abstract class Subscription extends FinancialRecord implements Billable {
    private LocalDate billingStartDate;
    private boolean active;
    private String associatedEmail;
    private final BillingCycle billingCycle;

    // İptal Planlama, Hatırlatıcı ve Kurumsal Sözleşme İhbar Süresi Alanları
    private boolean cancellationPlanned = false;
    private LocalDate plannedCancellationDate = null;
    private String cancellationReason = "";
    private int reminderDaysBefore = 3;
    private int contractNoticeDays = 0;

    // Şirket Yönetimi: Lisans Koltuğu ve Çalışan Atama (Offboarding) Alanları
    private int licenseTotalSeats = 1;
    private int licenseUsedSeats = 1;
    private String assignedMembers = "";

    protected Subscription(String title, BigDecimal baseAmount, Currency currency,
                           Category category, LocalDate billingStartDate,
                           String associatedEmail, BillingCycle billingCycle) {
        super(title, baseAmount, currency, category);
        this.billingStartDate = Objects.requireNonNull(billingStartDate, "Başlangıç tarihi boş olamaz");
        this.active = true;
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
        this.billingCycle = Objects.requireNonNull(billingCycle, "Ödeme periyodu boş olamaz");
    }

    protected Subscription(String id, String title, BigDecimal baseAmount, Currency currency,
                           Category category, LocalDate createdAt, LocalDate billingStartDate,
                           boolean active, String associatedEmail, BillingCycle billingCycle) {
        super(id, title, baseAmount, currency, category, createdAt);
        this.billingStartDate = Objects.requireNonNull(billingStartDate, "Başlangıç tarihi boş olamaz");
        this.active = active;
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
        this.billingCycle = Objects.requireNonNull(billingCycle, "Ödeme periyodu boş olamaz");
    }

    @Override
    public long getDaysUntilNextBilling(LocalDate referenceDate) {
        if (!active) {
            return -1;
        }
        LocalDate nextDate = getNextBillingDate(referenceDate);
        return ChronoUnit.DAYS.between(referenceDate, nextDate);
    }

    public LocalDate getBillingStartDate() {
        return billingStartDate;
    }

    public void setBillingStartDate(LocalDate billingStartDate) {
        this.billingStartDate = Objects.requireNonNull(billingStartDate);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getAssociatedEmail() {
        return associatedEmail;
    }

    public void setAssociatedEmail(String associatedEmail) {
        this.associatedEmail = (associatedEmail == null || associatedEmail.isBlank())
                ? "Belirtilmedi"
                : associatedEmail.trim();
    }

    public BillingCycle getBillingCycle() {
        return billingCycle;
    }

    public boolean isCancellationPlanned() {
        return cancellationPlanned;
    }

    public void setCancellationPlanned(boolean cancellationPlanned) {
        this.cancellationPlanned = cancellationPlanned;
    }

    public LocalDate getPlannedCancellationDate() {
        return plannedCancellationDate;
    }

    public void setPlannedCancellationDate(LocalDate plannedCancellationDate) {
        this.plannedCancellationDate = plannedCancellationDate;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason == null ? "" : cancellationReason.trim();
    }

    public int getReminderDaysBefore() {
        return reminderDaysBefore;
    }

    public void setReminderDaysBefore(int reminderDaysBefore) {
        this.reminderDaysBefore = Math.max(0, Math.min(60, reminderDaysBefore));
    }

    /**
     * Kurumsal sözleşmelerde otomatik yenileme öncesi iptal/fesih ihbar süresi (gün).
     * Örneğin 30 gün ise, yenileme tarihinden en geç 30 gün önce bildirim yapılmalıdır.
     */
    public int getContractNoticeDays() {
        return contractNoticeDays;
    }

    public void setContractNoticeDays(int contractNoticeDays) {
        this.contractNoticeDays = Math.max(0, Math.min(180, contractNoticeDays));
    }

    /**
     * Yenileme tarihinden {@link #contractNoticeDays} kadar önceki son fesih/ihbar bildirim tarihini döndürür.
     */
    public LocalDate getContractNoticeDeadlineDate(LocalDate referenceDate) {
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        LocalDate nextBilling = getNextBillingDate(ref);
        if (contractNoticeDays <= 0) {
            return nextBilling;
        }
        return nextBilling.minusDays(contractNoticeDays);
    }

    /**
     * Son sözleşme fesih/ihbar tarihine kalan gün sayısını döndürür.
     */
    public long getDaysUntilContractNoticeDeadline(LocalDate referenceDate) {
        if (!active) {
            return -1;
        }
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        return ChronoUnit.DAYS.between(ref, getContractNoticeDeadlineDate(ref));
    }

    /**
     * Kurumsal sözleşmenin ihbar süresine 14 gün veya daha az kaldığını (veya ihbar penceresine girildiğini) belirtir.
     */
    public boolean isWithinContractNoticeWindow(LocalDate referenceDate) {
        if (!active || cancellationPlanned || contractNoticeDays <= 0) {
            return false;
        }
        LocalDate ref = referenceDate == null ? LocalDate.now() : referenceDate;
        long daysUntilBilling = getDaysUntilNextBilling(ref);
        return daysUntilBilling >= 0 && daysUntilBilling <= (contractNoticeDays + 14L);
    }

    public int getLicenseTotalSeats() {
        return licenseTotalSeats;
    }

    public void setLicenseTotalSeats(int licenseTotalSeats) {
        this.licenseTotalSeats = Math.max(1, licenseTotalSeats);
        if (this.licenseUsedSeats > this.licenseTotalSeats) {
            this.licenseUsedSeats = this.licenseTotalSeats;
        }
    }

    public int getLicenseUsedSeats() {
        return licenseUsedSeats;
    }

    public void setLicenseUsedSeats(int licenseUsedSeats) {
        this.licenseUsedSeats = Math.max(0, Math.min(this.licenseTotalSeats, licenseUsedSeats));
    }

    public String getAssignedMembers() {
        return assignedMembers;
    }

    public void setAssignedMembers(String assignedMembers) {
        if (assignedMembers == null || assignedMembers.isBlank()) {
            this.assignedMembers = "";
            return;
        }
        this.assignedMembers = Arrays.stream(assignedMembers.split("[,;\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.joining(", "));
    }

    public List<String> getAssignedMemberList() {
        if (assignedMembers == null || assignedMembers.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(assignedMembers.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public boolean assignMemberToSeat(String memberEmail) {
        if (memberEmail == null || memberEmail.isBlank()) {
            return false;
        }
        String cleaned = memberEmail.trim();
        List<String> current = new ArrayList<>(getAssignedMemberList());
        boolean exists = current.stream().anyMatch(m -> m.equalsIgnoreCase(cleaned));
        if (exists) {
            return false;
        }
        current.add(cleaned);
        this.assignedMembers = String.join(", ", current);
        if (current.size() > this.licenseTotalSeats) {
            this.licenseTotalSeats = current.size();
        }
        if (this.licenseUsedSeats < current.size()) {
            this.licenseUsedSeats = Math.min(this.licenseTotalSeats, Math.max(this.licenseUsedSeats + 1, current.size()));
        }
        return true;
    }

    public boolean hasAssignedMember(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (associatedEmail != null && associatedEmail.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        return getAssignedMemberList().stream()
                .anyMatch(m -> m.toLowerCase(Locale.ROOT).contains(q));
    }

    public boolean removeAssignedMember(String memberEmailOrName) {
        if (memberEmailOrName == null || memberEmailOrName.isBlank()) {
            return false;
        }
        String target = memberEmailOrName.trim().toLowerCase(Locale.ROOT);
        List<String> current = new ArrayList<>(getAssignedMemberList());
        boolean removed = current.removeIf(m -> m.toLowerCase(Locale.ROOT).contains(target));
        if (removed) {
            this.assignedMembers = String.join(", ", current);
            if (this.licenseUsedSeats > 0) {
                this.licenseUsedSeats = Math.max(current.size(), this.licenseUsedSeats - 1);
            }
        }
        return removed;
    }

    public void scheduleCancellationPlan(LocalDate plannedDate, int reminderDaysBefore, String reason) {
        this.cancellationPlanned = true;
        this.plannedCancellationDate = plannedDate;
        this.setReminderDaysBefore(reminderDaysBefore);
        this.setCancellationReason(reason);
    }

    public void clearCancellationPlan() {
        this.cancellationPlanned = false;
        this.plannedCancellationDate = null;
        this.cancellationReason = "";
    }

    public LocalDate getNextRenewalDate() {
        return getNextBillingDate(LocalDate.now());
    }

    public double getAmount() {
        return getBaseAmount().doubleValue();
    }

    public void copyExtendedMetadataFrom(Subscription other) {
        if (other == null) return;
        copyTaxAndSeatMetadataFrom(other);
        this.setCancellationPlanned(other.isCancellationPlanned());
        this.setPlannedCancellationDate(other.getPlannedCancellationDate());
        this.setCancellationReason(other.getCancellationReason());
        this.setReminderDaysBefore(other.getReminderDaysBefore());
        this.setContractNoticeDays(other.getContractNoticeDays());
        this.setLicenseTotalSeats(other.getLicenseTotalSeats());
        this.setLicenseUsedSeats(other.getLicenseUsedSeats());
        this.setAssignedMembers(other.getAssignedMembers());
    }
}
