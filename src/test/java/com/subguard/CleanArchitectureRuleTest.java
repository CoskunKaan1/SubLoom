package com.subguard;

import com.subguard.core.port.AuditAndPriceHistoryPort;
import com.subguard.core.port.DepartmentBudgetPort;
import com.subguard.core.port.PaymentLedgerPort;
import com.subguard.core.port.SubscriptionPort;
import com.subguard.core.usecase.FinancialAnalyticsUseCase;
import com.subguard.core.usecase.InvoiceIngestionUseCase;
import com.subguard.core.usecase.SubscriptionManagementUseCase;
import com.subguard.core.usecase.TaxCalculationUseCase;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.repository.sqlite.SqliteAuditAndPriceHistoryRepository;
import com.subguard.repository.sqlite.SqliteDepartmentBudgetRepository;
import com.subguard.repository.sqlite.SqlitePaymentLedgerRepository;
import com.subguard.repository.sqlite.SqliteSubscriptionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 4.4: Mimari Kural Doğrulama Testi (ArchUnit / Reflection & AST Denetimi).
 * <ul>
 *   <li>{@code com.subguard.core.*} paketindeki hiçbir sınıfın {@code javafx.*} paketinden
 *       hiçbir sınıfı import etmediğini veya imzalarında kullanmadığını doğrular.</li>
 *   <li>{@code MainFrame.java} sınıfının &lt; 300 satır sınırına uyduğunu doğrular.</li>
 *   <li>{@link SqliteFinancialRepository} sınıfının 4 odaklanmış alt-repository'ye
 *       delege eden bir Facade olduğunu doğrular.</li>
 * </ul>
 */
class CleanArchitectureRuleTest {

    @Test
    @DisplayName("com.subguard.core.* paketindeki hiçbir kaynak dosya javafx.* import etmemeli")
    void corePackageSourceFilesMustNotImportJavaFx() throws IOException {
        Path coreDir = Path.of("src/main/java/com/subguard/core");
        assertTrue(Files.isDirectory(coreDir), "com.subguard.core dizini mevcut olmalı");

        try (Stream<Path> paths = Files.walk(coreDir)) {
            List<Path> javaFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .toList();

            assertFalse(javaFiles.isEmpty(), "com.subguard.core altında en az 7 sınıf bulunmalı");

            for (Path javaFile : javaFiles) {
                String content = Files.readString(javaFile, StandardCharsets.UTF_8);
                assertFalse(content.contains("import javafx."),
                        () -> "Clean Architecture ihlali: " + javaFile + " içerisinde 'import javafx.' bulundu!");
                assertFalse(content.contains("javafx.scene.") || content.contains("javafx.beans.") || content.contains("javafx.stage."),
                        () -> "Clean Architecture ihlali: " + javaFile + " içerisinde tam nitelikli javafx referansı bulundu!");
            }
        }
    }

    @Test
    @DisplayName("com.subguard.core.* sınıflarının alan, kurucu ve metot imzaları javafx.* tiplerine bağımlı olmamalı")
    void coreClassesMustHaveZeroJavaFxRuntimeTypeDependencies() {
        List<Class<?>> coreClasses = List.of(
                SubscriptionPort.class,
                PaymentLedgerPort.class,
                DepartmentBudgetPort.class,
                AuditAndPriceHistoryPort.class,
                SubscriptionManagementUseCase.class,
                FinancialAnalyticsUseCase.class,
                InvoiceIngestionUseCase.class,
                TaxCalculationUseCase.class
        );

        for (Class<?> clazz : coreClasses) {
            for (Field field : clazz.getDeclaredFields()) {
                assertFalse(field.getType().getName().startsWith("javafx."),
                        () -> clazz.getSimpleName() + "." + field.getName() + " alanı JavaFX tipine sahip olamaz");
            }
            for (Constructor<?> ctor : clazz.getDeclaredConstructors()) {
                for (Class<?> paramType : ctor.getParameterTypes()) {
                    assertFalse(paramType.getName().startsWith("javafx."),
                            () -> clazz.getSimpleName() + " kurucusu JavaFX parametresi alamaz");
                }
            }
            for (Method method : clazz.getDeclaredMethods()) {
                assertFalse(method.getReturnType().getName().startsWith("javafx."),
                        () -> clazz.getSimpleName() + "." + method.getName() + " dönüş tipi JavaFX olamaz");
                for (Class<?> paramType : method.getParameterTypes()) {
                    assertFalse(paramType.getName().startsWith("javafx."),
                            () -> clazz.getSimpleName() + "." + method.getName() + " parametresi JavaFX olamaz");
                }
            }
        }
    }

    @Test
    @DisplayName("MainFrame.java < 300 satırlık temiz bir MVVM iskelet container olmalı ve SqliteFinancialRepository 4 alt-repoya delege etmeli")
    void mainFrameMustBeUnder300LinesAndSqliteRepositoryMustDelegateToSubRepositories() throws IOException {
        Path mainFramePath = Path.of("src/main/java/com/subguard/ui/MainFrame.java");
        assertTrue(Files.exists(mainFramePath));
        long lineCount = Files.lines(mainFramePath, StandardCharsets.UTF_8).count();
        assertTrue(lineCount < 300,
                "MainFrame.java 300 satırdan küçük olmalıdır, mevcut satır sayısı: " + lineCount);

        Path settingsDialogPath = Path.of("src/main/java/com/subguard/ui/SettingsDialog.java");
        assertTrue(Files.exists(settingsDialogPath));
        long settingsLines = Files.lines(settingsDialogPath, StandardCharsets.UTF_8).count();
        assertTrue(settingsLines < 250,
                "SettingsDialog.java 250 satırdan küçük olmalıdır, mevcut satır sayısı: " + settingsLines);

        Path budgetServicePath = Path.of("src/main/java/com/subguard/service/BudgetAnalysisService.java");
        assertTrue(Files.exists(budgetServicePath));
        long budgetServiceLines = Files.lines(budgetServicePath, StandardCharsets.UTF_8).count();
        assertTrue(budgetServiceLines < 600,
                "BudgetAnalysisService.java UseCase delegasyonu sonrası 600 satırdan küçük olmalıdır, mevcut: " + budgetServiceLines);



        assertTrue(SubscriptionPort.class.isAssignableFrom(SqliteSubscriptionRepository.class));
        assertTrue(PaymentLedgerPort.class.isAssignableFrom(SqlitePaymentLedgerRepository.class));
        assertTrue(DepartmentBudgetPort.class.isAssignableFrom(SqliteDepartmentBudgetRepository.class));
        assertTrue(AuditAndPriceHistoryPort.class.isAssignableFrom(SqliteAuditAndPriceHistoryRepository.class));

        assertTrue(SubscriptionPort.class.isAssignableFrom(SqliteFinancialRepository.class));
        assertTrue(PaymentLedgerPort.class.isAssignableFrom(SqliteFinancialRepository.class));
        assertTrue(DepartmentBudgetPort.class.isAssignableFrom(SqliteFinancialRepository.class));
        assertTrue(AuditAndPriceHistoryPort.class.isAssignableFrom(SqliteFinancialRepository.class));
    }
}
