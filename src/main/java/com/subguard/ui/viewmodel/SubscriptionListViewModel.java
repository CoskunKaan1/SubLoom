package com.subguard.ui.viewmodel;

import com.subguard.core.usecase.InvoiceIngestionUseCase;
import com.subguard.core.usecase.InvoiceIngestionUseCase.IngestionResult;
import com.subguard.core.usecase.SubscriptionManagementUseCase;
import com.subguard.model.Category;
import com.subguard.model.FinancialRecord;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.OneTimeExpense;
import com.subguard.model.Subscription;
import com.subguard.repository.RepositoryPortAdapter;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.BudgetAnalysisService.BulkUpdateSpec;
import com.subguard.util.I18n;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * MVVM Katmanı: Abonelik ve harcama listesini, arama sorgusunu ({@link #searchQueryProperty()}),
 * kategori filtresini ({@link #selectedCategoryFilterProperty()}), departman filtresini
 * ({@link #selectedDepartmentFilterProperty()}), durum filtresini ve çoklu seçim durumunu
 * JavaFX {@link FilteredList} ve {@link SortedList} üzerinde reaktif olarak yöneten ViewModel sınıfı.
 */
public class SubscriptionListViewModel {

    private final BudgetAnalysisService budgetService;
    private final SubscriptionManagementUseCase subscriptionManagementUseCase;
    private final InvoiceIngestionUseCase invoiceIngestionUseCase;

    private final ObservableList<FinancialRecord> masterRecords = FXCollections.observableArrayList();
    private final FilteredList<FinancialRecord> filteredRecords = new FilteredList<>(masterRecords, r -> true);
    private final SortedList<FinancialRecord> sortedRecords = new SortedList<>(filteredRecords);

    private final StringProperty searchQuery = new SimpleStringProperty("");
    private final ObjectProperty<Category> selectedCategoryFilter = new SimpleObjectProperty<>(null);
    private final ObjectProperty<String> selectedDepartmentFilter = new SimpleObjectProperty<>(null);
    private final StringProperty selectedStatusFilter = new SimpleStringProperty(null);

    private final ObjectProperty<FinancialRecord> selectedRecord = new SimpleObjectProperty<>(null);
    private final ObservableSet<String> selectedRecordIds = FXCollections.observableSet(new LinkedHashSet<>());

    public SubscriptionListViewModel(BudgetAnalysisService budgetService) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService boş olamaz");
        RepositoryPortAdapter adapter = new RepositoryPortAdapter(budgetService.getRepository());
        this.subscriptionManagementUseCase = new SubscriptionManagementUseCase(adapter, adapter);
        this.invoiceIngestionUseCase = new InvoiceIngestionUseCase(
                adapter, adapter, adapter, budgetService.getExchangeRateProvider(), budgetService.getBaseCurrency()
        );

        this.sortedRecords.setComparator(
                Comparator.comparing(FinancialRecord::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(FinancialRecord::getTitle, String.CASE_INSENSITIVE_ORDER)
        );

        this.searchQuery.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedCategoryFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedDepartmentFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedStatusFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());

        reloadFromSource();
    }

    public SubscriptionListViewModel(BudgetAnalysisService budgetService,
                                     SubscriptionManagementUseCase subscriptionManagementUseCase,
                                     InvoiceIngestionUseCase invoiceIngestionUseCase) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService boş olamaz");
        this.subscriptionManagementUseCase = Objects.requireNonNull(subscriptionManagementUseCase, "subscriptionManagementUseCase boş olamaz");
        this.invoiceIngestionUseCase = Objects.requireNonNull(invoiceIngestionUseCase, "invoiceIngestionUseCase boş olamaz");

        this.sortedRecords.setComparator(
                Comparator.comparing(FinancialRecord::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(FinancialRecord::getTitle, String.CASE_INSENSITIVE_ORDER)
        );

        this.searchQuery.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedCategoryFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedDepartmentFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());
        this.selectedStatusFilter.addListener((obs, oldV, newV) -> recomputeFilterPredicate());

        reloadFromSource();
    }

    public ObservableList<FinancialRecord> displayedRecordsProperty() {
        return sortedRecords;
    }

    public List<FinancialRecord> getDisplayedRecords() {
        return new ArrayList<>(sortedRecords);
    }

    public StringProperty searchQueryProperty() {
        return searchQuery;
    }

    public String getSearchQuery() {
        return searchQuery.get();
    }

    public void setSearchQuery(String query) {
        searchQuery.set(query == null ? "" : query);
    }

    public ObjectProperty<Category> selectedCategoryFilterProperty() {
        return selectedCategoryFilter;
    }

    public Category getSelectedCategoryFilter() {
        return selectedCategoryFilter.get();
    }

    public void setSelectedCategoryFilter(Category category) {
        selectedCategoryFilter.set(category);
    }

    public ObjectProperty<String> selectedDepartmentFilterProperty() {
        return selectedDepartmentFilter;
    }

    public String getSelectedDepartmentFilter() {
        return selectedDepartmentFilter.get();
    }

    public void setSelectedDepartmentFilter(String department) {
        selectedDepartmentFilter.set((department == null || department.isBlank()) ? null : department.trim());
    }

    public StringProperty selectedStatusFilterProperty() {
        return selectedStatusFilter;
    }

    public String getSelectedStatusFilter() {
        return selectedStatusFilter.get();
    }

    public void setSelectedStatusFilter(String status) {
        selectedStatusFilter.set(status);
    }

    public ObjectProperty<FinancialRecord> selectedRecordProperty() {
        return selectedRecord;
    }

    public FinancialRecord getSelectedRecord() {
        return selectedRecord.get();
    }

    public void setSelectedRecord(FinancialRecord record) {
        selectedRecord.set(record);
    }

    public ObservableSet<String> getSelectedRecordIds() {
        return selectedRecordIds;
    }

    public SubscriptionManagementUseCase getSubscriptionManagementUseCase() {
        return subscriptionManagementUseCase;
    }

    public InvoiceIngestionUseCase getInvoiceIngestionUseCase() {
        return invoiceIngestionUseCase;
    }

    public final void reloadFromSource() {
        List<FinancialRecord> all = budgetService.getAllRecords();
        masterRecords.setAll(all);
        recomputeFilterPredicate();
        pruneInvalidSelections();
    }

    private void recomputeFilterPredicate() {
        final String kw = searchQuery.get() == null ? "" : searchQuery.get().trim().toLowerCase(Locale.forLanguageTag("tr-TR"));
        final Category catFilter = selectedCategoryFilter.get();
        final String deptFilter = selectedDepartmentFilter.get() == null ? "" : selectedDepartmentFilter.get().trim().toLowerCase(Locale.forLanguageTag("tr-TR"));
        final String statusRaw = selectedStatusFilter.get() == null ? "" : selectedStatusFilter.get().trim();

        Predicate<FinancialRecord> predicate = rec -> {
            if (rec == null) return false;
            if (catFilter != null && rec.getCategory() != catFilter) {
                return false;
            }
            if (!deptFilter.isEmpty()) {
                String recDept = rec.getDepartment() == null ? "" : rec.getDepartment().trim().toLowerCase(Locale.forLanguageTag("tr-TR"));
                String transDept = rec.getDepartment() == null ? "" : I18n.translateDepartment(rec.getDepartment()).trim().toLowerCase(Locale.forLanguageTag("tr-TR"));
                if (!recDept.equals(deptFilter) && !recDept.contains(deptFilter)
                        && !transDept.equals(deptFilter) && !transDept.contains(deptFilter)) {
                    return false;
                }
            }
            if (!matchesStatusFilter(rec, statusRaw)) {
                return false;
            }
            if (!kw.isEmpty()) {
                return matchesKeyword(rec, kw);
            }
            return true;
        };

        filteredRecords.setPredicate(predicate);
        pruneInvalidSelections();
    }

    private boolean matchesStatusFilter(FinancialRecord rec, String statusRaw) {
        if (statusRaw.isEmpty()
                || "Tümü".equalsIgnoreCase(statusRaw)
                || "All".equalsIgnoreCase(statusRaw)
                || I18n.t("filter.all.statuses", "Tümü").equalsIgnoreCase(statusRaw)) {
            return true;
        }
        if ("Aktif".equalsIgnoreCase(statusRaw)
                || "Active".equalsIgnoreCase(statusRaw)
                || I18n.t("status.active", "Aktif").equalsIgnoreCase(statusRaw)) {
            return rec instanceof Subscription s && s.isActive();
        }
        if ("Pasif".equalsIgnoreCase(statusRaw)
                || "Paused".equalsIgnoreCase(statusRaw)
                || I18n.t("status.paused", "Pasif").equalsIgnoreCase(statusRaw)) {
            return rec instanceof Subscription s && !s.isActive();
        }
        if ("İptal Planlandı".equalsIgnoreCase(statusRaw)
                || "Cancel Planned".equalsIgnoreCase(statusRaw)
                || I18n.t("status.cancel.planned", "İptal Planlandı").equalsIgnoreCase(statusRaw)) {
            return rec instanceof Subscription s && s.isCancellationPlanned();
        }
        if ("Tek Seferlik".equalsIgnoreCase(statusRaw)
                || "One-Time".equalsIgnoreCase(statusRaw)
                || I18n.t("status.onetime", "Tek Seferlik").equalsIgnoreCase(statusRaw)) {
            return rec instanceof OneTimeExpense;
        }
        return true;
    }

    private boolean matchesKeyword(FinancialRecord rec, String kw) {
        Locale tr = Locale.forLanguageTag("tr-TR");
        if (rec.getTitle() != null && rec.getTitle().toLowerCase(tr).contains(kw)) return true;
        if (rec.getDepartment() != null && rec.getDepartment().toLowerCase(tr).contains(kw)) return true;
        if (rec.getDepartment() != null && I18n.translateDepartment(rec.getDepartment()).toLowerCase(tr).contains(kw)) return true;
        if (rec.getPaymentMethod() != null && rec.getPaymentMethod().toLowerCase(tr).contains(kw)) return true;
        if (rec.getPaymentMethod() != null && I18n.translatePaymentMethod(rec.getPaymentMethod()).toLowerCase(tr).contains(kw)) return true;
        if (rec.getCategory() != null && rec.getCategory().getDisplayName().toLowerCase(tr).contains(kw)) return true;
        if (rec instanceof Subscription s) {
            if (s.getAssociatedEmail() != null && s.getAssociatedEmail().toLowerCase(tr).contains(kw)) return true;
            if (s.getAssignedMembers() != null && s.getAssignedMembers().toLowerCase(tr).contains(kw)) return true;
        }
        if (rec instanceof OneTimeExpense o) {
            return o.getVendor() != null && o.getVendor().toLowerCase(tr).contains(kw);
        }
        return false;
    }

    private void pruneInvalidSelections() {
        Set<String> validIds = new HashSet<>();
        for (FinancialRecord r : sortedRecords) {
            validIds.add(r.getId());
        }
        selectedRecordIds.retainAll(validIds);
        FinancialRecord currentSel = selectedRecord.get();
        if (currentSel != null) {
            String selId = currentSel.getId();
            FinancialRecord refreshed = sortedRecords.stream()
                    .filter(r -> r.getId().equals(selId))
                    .findFirst()
                    .orElse(null);
            selectedRecord.set(refreshed);
        }
    }

    public List<FinancialRecord> getSelectedRecordObjects() {
        List<FinancialRecord> list = new ArrayList<>();
        for (FinancialRecord r : budgetService.getAllRecords()) {
            if (selectedRecordIds.contains(r.getId())) {
                list.add(r);
            }
        }
        if (list.isEmpty() && selectedRecord.get() != null) {
            list.add(selectedRecord.get());
        }
        return list;
    }

    public void clearSelection() {
        selectedRecordIds.clear();
        selectedRecord.set(null);
    }

    public FinancialRecord addRecord(FinancialRecord record) {
        FinancialRecord saved = budgetService.addRecord(record);
        reloadFromSource();
        return saved;
    }

    public FinancialRecord updateRecord(FinancialRecord record) {
        FinancialRecord saved = budgetService.updateRecord(record);
        selectedRecord.set(saved);
        selectedRecordIds.clear();
        selectedRecordIds.add(saved.getId());
        reloadFromSource();
        return saved;
    }

    public int bulkUpdateRecords(Collection<String> ids, BulkUpdateSpec spec) {
        int count = budgetService.bulkUpdateRecords(ids, spec);
        reloadFromSource();
        return count;
    }

    public int toggleSelectedActive() {
        List<FinancialRecord> selList = getSelectedRecordObjects();
        if (selList.isEmpty()) return 0;
        if (selList.size() > 1) {
            List<String> ids = selList.stream().map(FinancialRecord::getId).toList();
            int count = budgetService.bulkToggleActiveRecords(ids);
            reloadFromSource();
            return count;
        }
        if (selList.get(0) instanceof Subscription sub) {
            sub.setActive(!sub.isActive());
            budgetService.updateRecord(sub);
            reloadFromSource();
            return 1;
        }
        return 0;
    }

    public int deleteSelectedRecords() {
        List<FinancialRecord> selList = getSelectedRecordObjects();
        if (selList.isEmpty()) return 0;
        if (selList.size() > 1) {
            List<String> ids = selList.stream().map(FinancialRecord::getId).toList();
            int removed = budgetService.bulkRemoveRecords(ids);
            clearSelection();
            reloadFromSource();
            return removed;
        }
        FinancialRecord target = selList.get(0);
        budgetService.removeRecord(target.getId());
        selectedRecordIds.remove(target.getId());
        selectedRecord.set(null);
        reloadFromSource();
        return 1;
    }

    public void convertMonthlyToAnnual(MonthlySubscription monthly) {
        budgetService.convertMonthlyToAnnual(monthly);
        reloadFromSource();
    }

    public IngestionResult ingestDetectedSubscriptions(List<DetectedSubscription> accepted, String workspaceId) {
        IngestionResult result = invoiceIngestionUseCase.ingestDetectedSubscriptions(accepted, workspaceId);
        reloadFromSource();
        return result;
    }
}
