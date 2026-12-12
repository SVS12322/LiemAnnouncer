package vn.liem.liemannouncer.storage;

import java.util.UUID;

/**
 * Luu trang thai bat/tat cua nguoi choi. Trieu khai SQLite hoac YAML.
 *
 * <p>Doc/ghi duoc goi tu main thread khi join/quit va khi toggle; implement
 * phai tu dam bao thread-safety (dung cache trong RAM + flush async).</p>
 */
public interface Storage {

    /** Nap toan bo du lieu (goi 1 lan khi enable). */
    void init();

    /** true neu nguoi choi da tat thong bao chat. */
    boolean isChatDisabled(UUID uuid);

    /** true neu nguoi choi da tat bossbar. */
    boolean isBossBarDisabled(UUID uuid);

    void setChatDisabled(UUID uuid, boolean disabled);

    void setBossBarDisabled(UUID uuid, boolean disabled);

    /** Xoa cache + dong ket noi (goi khi disable). */
    void close();
}
