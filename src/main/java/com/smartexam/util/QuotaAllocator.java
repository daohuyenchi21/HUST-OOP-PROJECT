package com.smartexam.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chia một tổng số lượng cho nhiều khóa theo trọng số, không vượt quá số lượng sẵn có của mỗi khóa.
 * <p>
 * Phương thức generic {@code <K>}: cùng một thuật toán dùng được cho topic ({@code Long}) hoặc tag
 * ({@code String}).
 */
public final class QuotaAllocator {
    private QuotaAllocator() {}

    /**
     * @param weights   trọng số của từng khóa (không âm); khóa không có trọng số được coi là 0
     * @param available số lượng tối đa có thể lấy của từng khóa; chỉ các khóa ở đây mới được chia
     * @param total     tổng cần chia
     * @return số lượng chia cho từng khóa, theo thứ tự khóa của {@code available}.
     *         Tổng kết quả bằng {@code min(total, tổng available)}. Phần lẻ được ưu tiên cho khóa có trọng số lớn hơn.
     */
    public static <K> Map<K, Integer> allocate(Map<K, Double> weights, Map<K, Integer> available, int total) {
        if (total < 0) throw new IllegalArgumentException("Tổng cần chia không được âm");
        Map<K, Integer> result = new LinkedHashMap<>();
        int capacity = 0;
        for (Map.Entry<K, Integer> entry : available.entrySet()) {
            if (entry.getValue() < 0) throw new IllegalArgumentException("Số lượng sẵn có không được âm: " + entry.getKey());
            if (weight(weights, entry.getKey()) < 0) throw new IllegalArgumentException("Trọng số không được âm: " + entry.getKey());
            result.put(entry.getKey(), 0);
            capacity += entry.getValue();
        }
        int remaining = Math.min(total, capacity);
        while (remaining > 0) {
            List<K> open = new ArrayList<>();
            for (K key : result.keySet()) if (result.get(key) < available.get(key)) open.add(key);
            double sum = 0;
            for (K key : open) sum += weight(weights, key);
            final double totalWeight = sum;
            // Tất cả khóa còn chỗ đều có trọng số 0 → chia đều.
            java.util.function.ToDoubleFunction<K> share = totalWeight > 0
                    ? key -> weight(weights, key) / totalWeight
                    : key -> 1.0 / open.size();

            int given = 0;
            final int round = remaining;
            for (K key : open) {
                int room = available.get(key) - result.get(key);
                int amount = Math.min(room, (int) Math.floor(round * share.applyAsDouble(key)));
                result.put(key, result.get(key) + amount);
                given += amount;
            }
            remaining -= given;
            if (given == 0) {
                // Phần lẻ: mỗi lượt cho thêm 1 vào khóa có trọng số lớn nhất còn chỗ.
                open.sort(Comparator.comparingDouble(share).reversed());
                for (K key : open) {
                    if (remaining == 0) break;
                    result.put(key, result.get(key) + 1);
                    remaining--;
                }
            }
        }
        return result;
    }

    private static <K> double weight(Map<K, Double> weights, K key) {
        Double value = weights.get(key);
        return value == null ? 0.0 : value;
    }
}
