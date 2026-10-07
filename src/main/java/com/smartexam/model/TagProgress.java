package com.smartexam.model;

public record TagProgress(long tagId, String tagName, String tagType, double earned,
                          double possible, double mastery) {}
