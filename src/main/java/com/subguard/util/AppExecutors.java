package com.subguard.util;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Uygulama genelinde dosya G/Ç (fatura/ekstre tarama, şifreli yedekleme) ve
 * ağ istekleri (TCMB canlı kur çekme, OAuth, sürüm kontrolü) için kullanılan
 * sınırlı boyutlu merkezi daemon iş parçacığı havuzları (ExecutorService).
 */
public final class AppExecutors {

    private static final AtomicInteger IO_COUNTER = new AtomicInteger(1);
    private static final AtomicInteger NET_COUNTER = new AtomicInteger(1);

    private static final ExecutorService IO_POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "subloom-io-" + IO_COUNTER.getAndIncrement());
        t.setDaemon(true);
        return t;
    });

    private static final ExecutorService NETWORK_POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "subloom-net-" + NET_COUNTER.getAndIncrement());
        t.setDaemon(true);
        return t;
    });

    private AppExecutors() {
    }

    /**
     * Yerel dosya sistemi, PDF/CSV/EML fatura tarama ve arka plan şifreleme görevleri için
     * 4 iş parçacıklı daemon havuzu döndürür.
     */
    public static ExecutorService io() {
        return IO_POOL;
    }

    /**
     * TCMB döviz kuru senkronizasyonu, Gmail API ve sürüm kontrolü gibi ağ görevleri için
     * 2 iş parçacıklı daemon havuzu döndürür.
     */
    public static ExecutorService network() {
        return NETWORK_POOL;
    }
}
