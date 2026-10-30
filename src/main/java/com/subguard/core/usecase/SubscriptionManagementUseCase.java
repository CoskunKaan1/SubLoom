package com.subguard.core.usecase;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.exception.EntityNotFoundException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.AccountType;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.ServicePreset;
import com.subguard.model.Subscription;
import com.subguard.service.BudgetAnalysisService.BulkUpdateSpec;
import com.subguard.service.ServiceTemplateCatalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Clean Architecture Use-Case: Abonelik ve finansal kayıtların yaşam döngüsünü
 * (ekleme, güncelleme, iptal planlama, hatırlatıcı güncelleme, pasife alma, silme,
 * yıllık plana geçiş, arama/filtreleme ve çalışan offboarding) yöneten saf Java iş mantığı sınıfı.
 * Hiçbir JavaFX veya UI paketine bağımlı değildir.
 */
public class SubscriptionManagementUseCase {

    private static final BigDecimal DEFAULT_ANNUAL_DISCOUNT_PERCENT = new BigDecimal("17.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private final SubscriptionPort subscriptionPort;
    private final AuditAndPriceHistoryPort auditAndPricePort;

    public SubscriptionManagementUseCase(SubscriptionPort subscriptionPort,
                                         AuditAndPriceHistoryPort auditAndPricePort) {
        this.subscriptionPort = Objects.requireNonNull(subscriptionPort, "subscriptionPort boş olamaz");
        this.auditAndPricePort = Objects.requireNonNull(auditAndPricePort, "auditAndPricePort boş olamaz");
    }

    public <R extends SubscriptionPort & AuditAndPriceHistoryPort> SubscriptionManagementUseCase(R repository) {
        this(repository, repository);
    }

    public void validateRecord(FinancialRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("Finansal kayıt nesnesi boş olamaz.");
        }
        if (record.getTitle() == null || record.getTitle().isBlank()) {
            throw new IllegalArgumentException("Kayıt başlığı boş bırakılamaz.");
        }
        if (record.getBaseAmount() == null || record.getBaseAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Tutar sıfırdan büyük olmalıdır.", record.getBaseAmount());
        }
        if (record.getCurrency() == null) {
            throw new IllegalArgumentException("Para birimi boş olamaz.");
        }
        if (record.getCategory() == null) {
            throw new IllegalArgumentException("Kategori boş olamaz.");
        }
        if (record instanceof Subscription sub && sub.getBillingStartDate() == null) {
            throw new IllegalArgumentException("Abonelik başlangıç tarihi boş olamaz.");
        }
        if (record instanceof OneTimeExpense exp && exp.getPurchaseDate() == null) {
            throw new IllegalArgumentException("Tek seferlik harcama tarihi boş olamaz.");
        }
    }

    public FinancialRecord addRecord(FinancialRecord record) {
        validateRecord(record);
        FinancialRecord saved = subscriptionPort.save(record, LocalDate.now(), "INITIAL_CREATE");
        auditAndPricePort.logAction(
                saved.getWorkspaceId(),
                "KAYIT_EKLENDI",
                saved.getTitle(),
                String.format("%s (%s %s)", saved.getRecordTypeLabel(), saved.getBaseAmount().toPlainString(), saved.getCurrency().name())
        );
        return saved;
    }

    public FinancialRecord updateRecord(FinancialRecord record) {
        return updateRecord(record, LocalDate.now(), "RECORD_UPDATE");
    }

    public FinancialRecord updateRecord(FinancialRecord record, LocalDate effectiveDate, String changeSource) {
        validateRecord(record);
        Optional<FinancialRecord> existingOpt = subscriptionPort.findById(record.getId());
        BigDecimal oldPrice = null;
        Currency oldCurrency = null;
        if (existingOpt.isPresent() && existingOpt.get() instanceof Subscription oldSub) {
            oldPrice = oldSub.getBaseAmount();
            oldCurrency = oldSub.getCurrency();
        }

        FinancialRecord saved = subscriptionPort.save(
                record,
                effectiveDate == null ? LocalDate.now() : effectiveDate,
                changeSource == null ? "RECORD_UPDATE" : changeSource
        );

        if (saved instanceof Subscription newSub
                && oldPrice != null
                && oldCurrency == newSub.getCurrency()
                && oldPrice.compareTo(newSub.getBaseAmount()) != 0) {
            List<com.subguard.model.PriceHistoryEntry> history = auditAndPricePort.findPriceHistoryBySubscription(newSub.getId());
            boolean alreadyRecorded = !history.isEmpty()
                    && history.get(history.size() - 1).getNewPrice().compareTo(newSub.getBaseAmount()) == 0;
            if (!alreadyRecorded) {
                auditAndPricePort.recordPriceChange(
                        newSub.getId(),
                        newSub.getTitle(),
                        oldPrice,
                        newSub.getBaseAmount(),
                        newSub.getCurrency(),
                        effectiveDate == null ? LocalDate.now() : effectiveDate,
                        changeSource == null ? "RECORD_UPDATE" : changeSource
                );
            }
        }

        auditAndPricePort.logAction(
                saved.getWorkspaceId(),
                "KAYIT_GUNCELLENDI",
                saved.getTitle(),
                String.format("%s (%s %s)", saved.getRecordTypeLabel(), saved.getBaseAmount().toPlainString(), saved.getCurrency().name())
        );
        return saved;
    }

    public Subscription scheduleCancellationPlan(String subscriptionId,
                                                 LocalDate plannedDate,
                                                 int reminderDaysBefore,
                                                 String reason) {
        if (plannedDate == null) {
            throw new IllegalArgumentException("Planlanan iptal tarihi boş olamaz.");
        }
        FinancialRecord record = subscriptionPort.findById(subscriptionId)
                .orElseThrow(() -> new EntityNotFoundException(subscriptionId));
        if (!(record instanceof Subscription sub)) {
            throw new IllegalArgumentException("Yalnızca abonelik kayıtları için iptal planlanabilir: " + subscriptionId);
        }
        sub.scheduleCancellationPlan(plannedDate, reminderDaysBefore, reason);
        subscriptionPort.save(sub, LocalDate.now(), "CANCELLATION_PLAN");
        auditAndPricePort.logAction(
                sub.getWorkspaceId(),
                "IPTAL_PLANLANDI",
                sub.getTitle(),
                String.format("Hedef tarih: %s, Hatırlatıcı: %d gün önce (%s)",
                        plannedDate, sub.getReminderDaysBefore(), sub.getCancellationReason())
        );
        return sub;
    }

    public Subscription clearCancellationPlan(String subscriptionId) {
        FinancialRecord record = subscriptionPort.findById(subscriptionId)
                .orElseThrow(() -> new EntityNotFoundException(subscriptionId));
        if (!(record instanceof Subscription sub)) {
            throw new IllegalArgumentException("Yalnızca abonelik kayıtları için iptal planı kaldırılabilir: " + subscriptionId);
        }
        sub.clearCancellationPlan();
        subscriptionPort.save(sub, LocalDate.now(), "CANCELLATION_CLEAR");
        auditAndPricePort.logAction(
                sub.getWorkspaceId(),
                "IPTAL_PLANI_KALDIRILDI",
                sub.getTitle(),
                "Planlanmış iptal kaydı temizlendi."
        );
        return sub;
    }

    public Subscription updateReminderDays(String subscriptionId, int reminderDaysBefore) {
        FinancialRecord record = subscriptionPort.findById(subscriptionId)
                .orElseThrow(() -> new EntityNotFoundException(subscriptionId));
        if (!(record instanceof Subscription sub)) {
            throw new IllegalArgumentException("Yalnızca abonelik kayıtları için hatırlatıcı güncellenebilir: " + subscriptionId);
        }
        sub.setReminderDaysBefore(reminderDaysBefore);
        subscriptionPort.save(sub, LocalDate.now(), "REMINDER_UPDATE");
        auditAndPricePort.logAction(
                sub.getWorkspaceId(),
                "HATIRLATICI_GUNCELLENDI",
                sub.getTitle(),
                "Hatırlatıcı gün sayısı: " + sub.getReminderDaysBefore()
        );
        return sub;
    }

    public Subscription toggleSubscriptionActive(String subscriptionId) {
        FinancialRecord record = subscriptionPort.findById(subscriptionId)
                .orElseThrow(() -> new EntityNotFoundException(subscriptionId));
        if (!(record instanceof Subscription sub)) {
            throw new IllegalArgumentException("Yalnızca abonelik kayıtları duraklatılabilir/aktifleştirilebilir: " + subscriptionId);
        }
        sub.setActive(!sub.isActive());
        subscriptionPort.save(sub, LocalDate.now(), "STATUS_TOGGLE");
        auditAndPricePort.logAction(
                sub.getWorkspaceId(),
                sub.isActive() ? "ABONELIK_AKTIFLESTIRILDI" : "ABONELIK_DURAKLATILDI",
                sub.getTitle(),
                sub.isActive() ? "Durum: Aktif" : "Durum: Pasif"
        );
        return sub;
    }

    public int bulkToggleActive(Collection<String> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) return 0;
        int changed = 0;
        for (String id : recordIds) {
            if (id == null || id.isBlank()) continue;
            Optional<FinancialRecord> opt = subscriptionPort.findById(id);
            if (opt.isPresent() && opt.get() instanceof Subscription sub) {
                sub.setActive(!sub.isActive());
                subscriptionPort.save(sub, LocalDate.now(), "BULK_STATUS_TOGGLE");
                changed++;
            }
        }
        if (changed > 0) {
            auditAndPricePort.logAction("TOPLU_DURUM_DEGISIMI", changed + " Kayıt", "Aktif/Pasif durumu toplu değiştirildi.");
        }
        return changed;
    }

    public int bulkUpdateRecords(Collection<String> recordIds, BulkUpdateSpec spec) {
        if (recordIds == null || recordIds.isEmpty() || spec == null || !spec.hasAnyChange()) {
            return 0;
        }
        int updatedCount = 0;
        for (String id : recordIds) {
            if (id == null || id.isBlank()) continue;
            Optional<FinancialRecord> opt = subscriptionPort.findById(id);
            if (opt.isEmpty()) continue;
            FinancialRecord record = opt.get();

            if (spec.newCategory() != null) {
                record.setCategory(spec.newCategory());
            }
            if (spec.newDepartment() != null && !spec.newDepartment().isBlank()) {
                record.setDepartment(spec.newDepartment().trim());
            }
            if (spec.newPaymentMethod() != null && !spec.newPaymentMethod().isBlank()) {
                record.setPaymentMethod(spec.newPaymentMethod().trim());
            }
            if (spec.newCurrency() != null) {
                record.setCurrency(spec.newCurrency());
            }
            if (spec.fixedNewAmount() != null && spec.fixedNewAmount().compareTo(BigDecimal.ZERO) > 0) {
                record.setBaseAmount(spec.fixedNewAmount().setScale(2, RoundingMode.HALF_UP));
            } else if (spec.percentagePriceChange() != null && spec.percentagePriceChange().compareTo(BigDecimal.ZERO) != 0) {
                BigDecimal factor = BigDecimal.ONE.add(
                        spec.percentagePriceChange().divide(HUNDRED, 6, RoundingMode.HALF_UP)
                );
                BigDecimal adjusted = record.getBaseAmount().multiply(factor).setScale(2, RoundingMode.HALF_UP);
                if (adjusted.compareTo(BigDecimal.ZERO) > 0) {
                    record.setBaseAmount(adjusted);
                }
            }
            if (record instanceof Subscription sub) {
                if (spec.newAssociatedEmail() != null && !spec.newAssociatedEmail().isBlank()) {
                    sub.setAssociatedEmail(spec.newAssociatedEmail().trim());
                }
                if (spec.newActiveState() != null) {
                    sub.setActive(spec.newActiveState());
                }
                if (spec.newReminderDaysBefore() != null) {
                    sub.setReminderDaysBefore(spec.newReminderDaysBefore());
                }
                if (spec.addMemberEmail() != null && !spec.addMemberEmail().isBlank()) {
                    sub.assignMemberToSeat(spec.addMemberEmail().trim());
                }
                if (spec.removeMemberEmail() != null && !spec.removeMemberEmail().isBlank()) {
                    sub.removeAssignedMember(spec.removeMemberEmail().trim());
                }
            }
            subscriptionPort.save(record, LocalDate.now(), "BULK_UPDATE");
            updatedCount++;
        }
        if (updatedCount > 0) {
            auditAndPricePort.logAction("TOPLU_GUNCELLEME", updatedCount + " Kayıt", "Toplu düzenleme uygulandı.");
        }
        return updatedCount;
    }

    public void deleteRecord(String id) {
        FinancialRecord existing = subscriptionPort.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(id));
        subscriptionPort.deleteById(id);
        auditAndPricePort.logAction(
                existing.getWorkspaceId(),
                "KAYIT_SILINDI",
                existing.getTitle(),
                "Kayıt silindi (ID: " + id + ")"
        );
    }

    public int bulkDeleteRecords(Collection<String> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) return 0;
        int removed = 0;
        for (String id : recordIds) {
            if (id == null || id.isBlank()) continue;
            Optional<FinancialRecord> existing = subscriptionPort.findById(id);
            if (existing.isPresent()) {
                subscriptionPort.deleteById(id);
                removed++;
            }
        }
        if (removed > 0) {
            auditAndPricePort.logAction("TOPLU_SILME", removed + " Kayıt", "Seçili kayıtlar toplu olarak silindi.");
        }
        return removed;
    }

    public AnnualSubscription convertMonthlyToAnnual(MonthlySubscription monthly) {
        Objects.requireNonNull(monthly, "Dönüştürülecek aylık abonelik boş olamaz.");
        Optional<ServiceTemplateCatalog.AnnualPlanMapping> mappingOpt = ServiceTemplateCatalog.findAnnualPlanMapping(monthly);

        AnnualSubscription annual;
        if (mappingOpt.isPresent()) {
            ServiceTemplateCatalog.AnnualPlanMapping mapping = mappingOpt.get();
            BigDecimal discountPct = mapping.calculateDiscountPercent();
            String annualTitle = mapping.serviceName() + " (" + mapping.annualPlanName() + ")";
            annual = new AnnualSubscription(
                    monthly.getId(),
                    annualTitle,
                    mapping.catalogAnnualAmount(),
                    monthly.getCurrency(),
                    monthly.getCategory(),
                    monthly.getCreatedAt(),
                    monthly.getBillingStartDate(),
                    monthly.isActive(),
                    monthly.getAssociatedEmail(),
                    discountPct
            );
        } else {
            BigDecimal grossAnnual = monthly.getBaseAmount()
                    .multiply(new BigDecimal("12"))
                    .setScale(2, RoundingMode.HALF_UP);
            annual = new AnnualSubscription(
                    monthly.getId(),
                    monthly.getTitle(),
                    grossAnnual,
                    monthly.getCurrency(),
                    monthly.getCategory(),
                    monthly.getCreatedAt(),
                    monthly.getBillingStartDate(),
                    monthly.isActive(),
                    monthly.getAssociatedEmail(),
                    DEFAULT_ANNUAL_DISCOUNT_PERCENT
            );
        }
        annual.copyExtendedMetadataFrom(monthly);
        subscriptionPort.save(annual, LocalDate.now(), "ANNUAL_CONVERSION");
        auditAndPricePort.logAction(
                annual.getWorkspaceId(),
                "YILLIK_PLANA_GECIS",
                annual.getTitle(),
                "Aylık plandan yıllık aboneliğe dönüştürüldü."
        );
        return annual;
    }

    public int offboardMemberFromAllSubscriptions(String memberEmailOrName) {
        if (memberEmailOrName == null || memberEmailOrName.isBlank()) {
            return 0;
        }
        String query = memberEmailOrName.trim();
        int affectedCount = 0;
        for (FinancialRecord record : subscriptionPort.findAll()) {
            if (record instanceof Subscription sub) {
                boolean modified = sub.removeAssignedMember(query);
                if (sub.getAssociatedEmail() != null
                        && sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) {
                    sub.setAssociatedEmail("Belirtilmedi");
                    modified = true;
                }
                if (modified) {
                    subscriptionPort.save(sub, LocalDate.now(), "MEMBER_OFFBOARDING");
                    affectedCount++;
                }
            }
        }
        if (affectedCount > 0) {
            auditAndPricePort.logAction(
                    "CALISAN_OFFBOARDING",
                    query,
                    affectedCount + " abonelikten çalışan erişimi ve koltuk ataması kaldırıldı."
            );
        }
        return affectedCount;
    }

    public List<FinancialRecord> searchRecords(String keyword, Category categoryFilter, String statusFilter) {
        String query = (keyword == null) ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String allLabel = com.subguard.util.I18n.t("filter.all.statuses", "Tümü");
        String activeLabel = com.subguard.util.I18n.t("status.active", "Aktif");
        String pausedLabel = com.subguard.util.I18n.t("status.paused", "Pasif");
        String cancelLabel = com.subguard.util.I18n.t("status.cancel.planned", "İptal Planlandı");
        String oneTimeLabel = com.subguard.util.I18n.t("status.onetime", "Tek Seferlik");

        return subscriptionPort.findAll().stream()
                .filter(record -> categoryFilter == null || record.getCategory() == categoryFilter)
                .filter(record -> {
                    if (statusFilter == null || statusFilter.isBlank()
                            || statusFilter.equalsIgnoreCase(allLabel)
                            || "TÜMÜ".equalsIgnoreCase(statusFilter)
                            || "ALL".equalsIgnoreCase(statusFilter)) {
                        return true;
                    }
                    String upperTr = statusFilter.toUpperCase(TR_LOCALE);
                    String upperRoot = statusFilter.toUpperCase(Locale.ROOT);
                    if (statusFilter.equalsIgnoreCase(activeLabel)
                            || "AKTİF".equals(upperTr) || "AKTIF".equals(upperRoot) || "ACTIVE".equals(upperRoot)) {
                        return (record instanceof Subscription sub) && sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(pausedLabel)
                            || "PASİF".equals(upperTr) || "PASIF".equals(upperRoot) || "PAUSED".equals(upperRoot)) {
                        return (record instanceof Subscription sub) && !sub.isActive();
                    }
                    if (statusFilter.equalsIgnoreCase(cancelLabel)
                            || upperTr.contains("İPTAL") || upperRoot.contains("IPTAL") || upperRoot.contains("CANCEL")) {
                        return (record instanceof Subscription sub) && sub.isCancellationPlanned();
                    }
                    if (statusFilter.equalsIgnoreCase(oneTimeLabel)
                            || "TEK SEFERLİK".equals(upperTr) || "TEK SEFERLIK".equals(upperRoot) || "ONE-TIME".equals(upperRoot)) {
                        return record instanceof OneTimeExpense;
                    }
                    return true;
                })
                .filter(record -> {
                    if (query.isEmpty()) return true;
                    boolean titleMatch = record.getTitle().toLowerCase(Locale.ROOT).contains(query);
                    boolean deptMatch = record.getDepartment() != null && record.getDepartment().toLowerCase(Locale.ROOT).contains(query);
                    boolean emailOrVendorMatch = (record instanceof Subscription sub)
                            ? sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(query)
                            : (record instanceof OneTimeExpense exp && exp.getVendor().toLowerCase(Locale.ROOT).contains(query));
                    return titleMatch || deptMatch || emailOrVendorMatch;
                })
                .collect(Collectors.toList());
    }

    public void sanitizeCompanyStudentRecords(String companyFallbackEmail) {
        String cleanEmail = (companyFallbackEmail == null || companyFallbackEmail.isBlank())
                ? "finans@sirket.com" : companyFallbackEmail;
        for (FinancialRecord record : new ArrayList<>(subscriptionPort.findAll())) {
            String titleLower = record.getTitle() == null ? "" : record.getTitle().toLowerCase(Locale.ROOT);
            if (titleLower.contains("öğrenci") || titleLower.contains("ogrenci") || titleLower.contains("student")) {
                subscriptionPort.deleteById(record.getId());
                continue;
            }
            if (record instanceof Subscription sub && sub.getAssociatedEmail() != null) {
                String mailLower = sub.getAssociatedEmail().toLowerCase(Locale.ROOT);
                if (mailLower.contains("ogrenci@") || mailLower.contains("marmara.edu")) {
                    sub.setAssociatedEmail(cleanEmail);
                    subscriptionPort.save(sub);
                }
            }
        }
    }

    public void ensureCompanyDepartmentsAssigned() {
        List<FinancialRecord> all = subscriptionPort.findAll();
        for (FinancialRecord rec : all) {
            String currentDept = rec.getDepartment();
            if (currentDept == null || currentDept.isBlank() || currentDept.equalsIgnoreCase("Genel")) {
                String suggested = ServiceTemplateCatalog.suggestDepartmentForService(rec.getTitle(), rec.getCategory());
                if (suggested != null && !suggested.isBlank() && !suggested.equalsIgnoreCase("Genel")) {
                    rec.setDepartment(suggested);
                    subscriptionPort.save(rec);
                }
            }
        }
    }

    public List<Subscription> findSubscriptionsByEmail(String emailQuery) {
        if (emailQuery == null || emailQuery.isBlank()) return Collections.emptyList();
        String normalized = emailQuery.trim().toLowerCase(Locale.ROOT);
        return subscriptionPort.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(sub -> sub.getAssociatedEmail().toLowerCase(Locale.ROOT).contains(normalized))
                .collect(Collectors.toList());
    }

    public List<Subscription> findSubscriptionsByAssignedMember(String memberQuery) {
        if (memberQuery == null || memberQuery.isBlank()) return Collections.emptyList();
        return subscriptionPort.findAll().stream()
                .filter(Subscription.class::isInstance)
                .map(Subscription.class::cast)
                .filter(Subscription::isActive)
                .filter(sub -> sub.hasAssignedMember(memberQuery))
                .collect(Collectors.toList());
    }

    public List<FinancialRecord> loadOptionalDemoSubscriptions(AccountType accountType, String associatedEmail) {
        List<ServicePreset> presets = ServiceTemplateCatalog.getPresetsForAccountType(
                accountType == null ? AccountType.PERSONAL : accountType
        );
        String email = (associatedEmail == null || associatedEmail.isBlank()) ? "demo@subloom.local" : associatedEmail.trim();
        List<FinancialRecord> created = new ArrayList<>();
        int limit = Math.min(3, presets.size());
        for (int i = 0; i < limit; i++) {
            Subscription sub = presets.get(i).createSubscriptionInstance(LocalDate.now().minusDays(i * 5L), email);
            created.add(addRecord(sub));
        }
        return created;
    }

    public List<FinancialRecord> findAllRecords() {
        return subscriptionPort.findAll();
    }

    public Optional<FinancialRecord> findById(String id) {
        return subscriptionPort.findById(id);
    }

    public List<Subscription> findActiveSubscriptions() {
        return subscriptionPort.findActiveSubscriptions();
    }
}
