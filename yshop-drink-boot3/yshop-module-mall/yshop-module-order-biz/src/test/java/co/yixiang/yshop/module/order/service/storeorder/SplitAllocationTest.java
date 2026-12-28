package co.yixiang.yshop.module.order.service.storeorder;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SplitAllocationTest {
    private static final long MAX = 999_999_999;

    /** Tiền của từng phần khi trả lần lượt theo thứ tự cho trước. */
    private static List<Long> split(long discount, List<Long> parts) {
        long gross = parts.stream().mapToLong(Long::longValue).sum();
        long before = 0;
        var amounts = new ArrayList<Long>();
        for (long items : parts) {
            amounts.add(SplitAllocation.due(discount, gross, before, items));
            before += items;
        }
        return amounts;
    }

    private static long sum(List<Long> values) {
        return values.stream().mapToLong(Long::longValue).sum();
    }

    @Test
    void chargesTheMenuPriceWhenThereIsNoDiscount() {
        assertEquals(List.of(44_000L, 32_000L, 0L), split(0, List.of(44_000L, 32_000L, 0L)));
    }

    @Test
    void lastPartTakesTheRounding() {
        // 10 đồng chia ba phần bằng nhau: 3, 4, 3.
        assertEquals(List.of(29_997L, 29_996L, 29_997L), split(10, List.of(30_000L, 30_000L, 30_000L)));
        assertEquals(List.of(99L, 100L), split(1, List.of(100L, 100L)));
    }

    @Test
    void acceptsAFreeOrderAndTheLargestOrder() {
        assertEquals(List.of(0L, 0L), split(100, List.of(40L, 60L)));
        assertEquals(0, SplitAllocation.due(0, 0, 0, 0));
        assertEquals(0, SplitAllocation.due(MAX, MAX, 0, MAX));
        assertEquals(1, sum(split(MAX - 1, List.of(MAX - 7, 3L, 4L))));
    }

    @Test
    void refusesPartsOutsideTheOrder() {
        for (long[] bad : new long[][]{{-1, 10, 0, 1}, {11, 10, 0, 1}, {1, 10, -1, 1}, {1, 10, 0, -1}, {1, 10, 6, 5}}) {
            assertThrows(IllegalArgumentException.class, () -> SplitAllocation.due(bad[0], bad[1], bad[2], bad[3]));
        }
    }

    @Test
    void anyOrderAndNumberOfPartsAddsUpToTheOrderTotal() {
        var random = new Random(20261228);
        for (int round = 0; round < 20_000; round++) {
            int count = 1 + random.nextInt(8);
            long largest = random.nextBoolean() ? 60 : MAX / count;
            var parts = new ArrayList<Long>();
            for (int i = 0; i < count; i++) {
                parts.add(random.nextLong(largest + 1));
            }
            long gross = sum(parts);
            long discount = random.nextLong(gross + 1);
            for (int order = 0; order < 3; order++) {
                Collections.shuffle(parts, random);
                var amounts = split(discount, parts);
                assertEquals(gross - discount, sum(amounts), () -> discount + " " + parts);
                for (int i = 0; i < count; i++) {
                    long amount = amounts.get(i);
                    long items = parts.get(i);
                    assertTrue(amount >= 0 && amount <= items, () -> discount + " " + parts + " -> " + amounts);
                    // Mỗi phần lệch không quá một đồng so với chia đúng tỷ lệ.
                    double exact = items - (double) discount * items / Math.max(1, gross);
                    assertTrue(Math.abs(amount - exact) <= 1.000001, () -> discount + " " + parts + " -> " + amounts);
                }
            }
        }
    }
}
