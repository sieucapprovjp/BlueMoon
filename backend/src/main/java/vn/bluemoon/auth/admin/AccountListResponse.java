package vn.bluemoon.auth.admin;

import java.util.List;
import vn.bluemoon.auth.AccountResponse;

/** Flat pagination metadata, as in the other list contracts. */
public record AccountListResponse(List<AccountResponse> items, int page, int size, long totalElements,
    long totalPages) {}
