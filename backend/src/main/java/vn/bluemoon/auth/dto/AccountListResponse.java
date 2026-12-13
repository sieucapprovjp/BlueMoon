package vn.bluemoon.auth.dto;

import java.util.List;

public record AccountListResponse(List<AccountResponse> items, int page, int size, long totalElements, int totalPages) {
  public static AccountListResponse from(List<AccountResponse> items, PageMetadata page) {
    return new AccountListResponse(items, page.page(), page.size(), page.totalElements(), page.totalPages());
  }
}
