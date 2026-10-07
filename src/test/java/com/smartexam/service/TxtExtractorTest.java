package com.smartexam.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TxtExtractorTest {
    @Test void keepsValidBlocksAndReportsInvalidBlocks() {
        String input = """
            #TOPIC: OOP-01-TongQuan
            #TAGS: midterm, ly-thuyet
            [MCQ|D:2]
            Q: OOP là gì?
            A. Lập trình hướng đối tượng
            B. Hệ quản trị dữ liệu
            C. Giao thức mạng
            D. Hệ điều hành
            ANS: A
            SOLUTION: A là đáp án đúng.
            ---
            [TF|D:1]
            Q: Block lỗi
            a. Một
            b. Hai
            c. Ba
            d. Bốn
            ANS: D S D S
            ---
            """;
        ExtractionResult result = new TxtExtractor().extract(input);
        assertEquals(1, result.questions().size());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).reason().contains("SOLUTION"));
        assertEquals(2, result.questions().get(0).difficulty());
    }
}
