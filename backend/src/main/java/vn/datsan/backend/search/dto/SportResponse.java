package vn.datsan.backend.search.dto;

import java.util.UUID;

/** Môn thể thao trong danh mục {@code sports}; cũng là phần tử {@code sports} của một địa điểm. */
public record SportResponse(UUID id, String name) {
}
