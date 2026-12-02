package com.smartexam.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuotaAllocatorTest {
    private static <K> Map<K, Integer> sameAvailability(Map<K, Double> weights, int each) {
        Map<K, Integer> available = new LinkedHashMap<>();
        weights.keySet().forEach(key -> available.put(key, each));
        return available;
    }

    @Test void splitsProportionallyAndGivesTheRemainderToTheHeaviestKey() {
        Map<Long, Double> weights = new LinkedHashMap<>();
        weights.put(8L, 0.8);   // Đa hình, mastery 0,3
        weights.put(10L, 0.6);  // Ngoại lệ, chưa làm
        weights.put(6L, 0.2);   // Kế thừa, mastery 0,9
        Map<Long, Integer> quota = QuotaAllocator.allocate(weights, sameAvailability(weights, 100), 20);
        assertEquals(Map.of(8L, 11, 10L, 7, 6L, 2), quota);
    }

    @Test void movesTheShortfallOfAFullKeyToTheOthers() {
        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("weak", 1.0);
        weights.put("strong", 0.1);
        Map<String, Integer> available = new LinkedHashMap<>();
        available.put("weak", 2);
        available.put("strong", 10);
        assertEquals(Map.of("weak", 2, "strong", 4), QuotaAllocator.allocate(weights, available, 6));
    }

    @Test void neverHandsOutMoreThanIsAvailable() {
        Map<String, Double> weights = Map.of("a", 1.0, "b", 1.0);
        Map<String, Integer> quota = QuotaAllocator.allocate(weights, Map.of("a", 2, "b", 3), 50);
        assertEquals(5, quota.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test void zeroWeightsAreSplitEvenly() {
        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("a", 0.0);
        weights.put("b", 0.0);
        assertEquals(Map.of("a", 2, "b", 2), QuotaAllocator.allocate(weights, sameAvailability(weights, 10), 4));
    }

    @Test void rejectsNegativeInput() {
        assertThrows(IllegalArgumentException.class, () -> QuotaAllocator.allocate(Map.of("a", 1.0), Map.of("a", 1), -1));
        assertThrows(IllegalArgumentException.class, () -> QuotaAllocator.allocate(Map.of("a", -1.0), Map.of("a", 1), 1));
    }
}
