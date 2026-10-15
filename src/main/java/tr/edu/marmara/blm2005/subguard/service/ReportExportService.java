package tr.edu.marmara.blm2005.subguard.service;

import tr.edu.marmara.blm2005.subguard.exception.DataPersistenceException;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;
import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Adım 3: Exportable arayüzünü kullanarak tüm abonelik ve harcamaları CSV veya JSON dosyasına aktaran servis.
 */
public class ReportExportService {

    public void exportToCsv(List<FinancialRecord> records, ExchangeRateProvider rateProvider, Path targetPath) {
        List<String> lines = new ArrayList<>();
        lines.add("ID,Baslik,Tur,Kategori,OrijinalTutar,ParaBirimi,AylikTLKarsiligi");
        for (FinancialRecord record : records) {
            String row = record.toCsvRow() + "," + record.calculateMonthlyCostInTRY(rateProvider).toPlainString();
            lines.add(row);
        }
        try {
            Files.write(targetPath, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataPersistenceException("CSV dışa aktarma hatası: " + e.getMessage(), e);
        }
    }

    public void exportToJson(List<FinancialRecord> records, ExchangeRateProvider rateProvider, Path targetPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < records.size(); i++) {
            FinancialRecord r = records.get(i);
            String baseJson = r.toJsonString();
            String enriched = baseJson.substring(0, baseJson.length() - 1)
                    + ",\"monthlyCostTRY\":" + r.calculateMonthlyCostInTRY(rateProvider).toPlainString() + "}";
            sb.append("  ").append(enriched);
            if (i < records.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }
        sb.append("]\n");
        try {
            Files.writeString(targetPath, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataPersistenceException("JSON dışa aktarma hatası: " + e.getMessage(), e);
        }
    }
}
