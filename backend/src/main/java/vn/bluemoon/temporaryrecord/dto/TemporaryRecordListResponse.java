package vn.bluemoon.temporaryrecord.dto;

import java.util.List;

/** Flat pagination metadata, as specified by D1; does not change the apartment response. */
public record TemporaryRecordListResponse(
    List<TemporaryRecordResponse> items, int page, int size, long totalElements, long totalPages) {}
