package vn.bluemoon.person.dto;

import java.util.List;
import vn.bluemoon.common.dto.PageMetadata;

public record PersonListResponse(
    List<PersonResponse> items,
    PageMetadata page
) {}
