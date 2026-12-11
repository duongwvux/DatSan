package vn.datsan.backend.offer.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.offer.dto.AnnouncementResponse;
import vn.datsan.backend.offer.service.AnnouncementService;

/** Trang Nổi bật: thông báo/khuyến mãi đã duyệt và còn hạn, xem không cần đăng nhập. */
@RestController
@RequestMapping("/api/v1/announcements")
@RequiredArgsConstructor
public class AnnouncementController {
    private final AnnouncementService announcements;

    @GetMapping
    public PageResponse<AnnouncementResponse> list(
            @RequestParam(required = false) UUID venueId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return announcements.publicList(venueId, page, size);
    }
}
