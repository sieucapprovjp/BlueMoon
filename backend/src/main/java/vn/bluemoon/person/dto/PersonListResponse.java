package vn.bluemoon.person.dto;

import vn.bluemoon.common.dto.PageMetadata;

import java.util.List;

public record PersonListResponse(
        List<PersonResponse> items,
        PageMetadata page
) {}