package vn.datsan.backend.search.dto;

/** Một dòng bảng giá công khai; giá tính bằng VND cho mỗi giờ. */
public record PriceTableRow(String courtName, String label, String startTime, String endTime, long pricePerHour) {
}
