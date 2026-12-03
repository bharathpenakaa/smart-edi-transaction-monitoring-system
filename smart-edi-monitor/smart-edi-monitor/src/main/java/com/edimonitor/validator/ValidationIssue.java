package com.edimonitor.validator;

/** txnControl is null for envelope-level (ISA/GS) problems that affect the whole interchange. */
public record ValidationIssue(String code, String message, String txnControl) { }
