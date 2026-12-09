package ca.bc.gov.nrs.hbs.api.service.v1.report;

import org.springframework.http.MediaType;

/** A generated report; {@code jobNumber} is the "Request No:" it prints (and its log entry). */
public record HbsReportResult(byte[] content, String filename, MediaType mediaType, String jobNumber) {}
