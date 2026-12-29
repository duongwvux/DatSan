package vn.datsan.backend.search;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VenueSearchApiTest {
    private static final String VENUES = "/api/v1/venues";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    String district;
    String badmintonName;
    UUID badminton;
    UUID pickleball;
    UUID football;
    UUID venueA;
    UUID venueB;
    UUID venueC;
    UUID hiddenVenue;

    /**
     * A: cầu lông (sân pickleball bị ẩn), 2 đánh giá 5 và 4 sao. B: bóng đá, 1 đánh giá 3 sao, gần Hồ Tây.
     * C: cầu lông, chưa có vị trí và đánh giá. Địa điểm ẩn không bao giờ xuất hiện.
     * Mỗi test dùng một quận riêng để không lẫn với dữ liệu của test khác.
     */
    @BeforeEach
    void setUp() {
        SearchFixture data = new SearchFixture(jdbc);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        district = "Quận " + suffix;
        badmintonName = "Cầu lông " + suffix;
        badminton = data.sport(badmintonName);
        pickleball = data.sport("Pickleball " + suffix);
        football = data.sport("Bóng đá " + suffix);

        venueA = data.venue("Sân Alpha", district, 21.0245, 105.8095, "ACTIVE");
        UUID courtA = data.court(venueA, badminton, "Sân 1", "ACTIVE");
        data.court(venueA, pickleball, "Sân 2", "HIDDEN");
        data.hours(courtA, 1, "06:00", "22:00", false);
        data.hours(courtA, 7, "06:00", "22:00", true);
        data.rated(courtA, 5);
        data.rated(courtA, 4);

        venueB = data.venue("Sân Beta", district, 21.0583, 105.8103, "ACTIVE");
        data.rated(data.court(venueB, football, "Sân 5 số 1", "ACTIVE"), 3);

        venueC = data.venue("Sân Gamma", district, null, null, "ACTIVE");
        data.court(venueC, badminton, "Sân 1", "ACTIVE");

        hiddenVenue = data.venue("Sân ẩn", district, 21.0, 105.8, "HIDDEN");
        data.court(hiddenVenue, badminton, "Sân 1", "ACTIVE");
    }

    @Test
    void listsPublicVenuesByRatingWithoutLogin() throws Exception {
        mvc.perform(get(VENUES).param("district", district))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        venueA.toString(), venueB.toString(), venueC.toString())))
                .andExpect(jsonPath("$.items[0].name").value("Sân Alpha"))
                .andExpect(jsonPath("$.items[0].district").value(district))
                .andExpect(jsonPath("$.items[0].ratingAverage").value(4.5))
                .andExpect(jsonPath("$.items[0].ratingCount").value(2))
                .andExpect(jsonPath("$.items[0].sports", hasSize(1)))
                .andExpect(jsonPath("$.items[0].sports[0].id").value(badminton.toString()))
                .andExpect(jsonPath("$.items[0].sports[0].name").value(badmintonName))
                .andExpect(jsonPath("$.items[0].location.lat").value(21.0245))
                .andExpect(jsonPath("$.items[0].location.lng").value(105.8095))
                .andExpect(jsonPath("$.items[0].minPricePerHour").value(0))
                .andExpect(jsonPath("$.items[0].featured").value(false))
                .andExpect(jsonPath("$.items[0].coverImageUrl").isEmpty())
                .andExpect(jsonPath("$.items[0].distanceKm").isEmpty())
                .andExpect(jsonPath("$.items[1].ratingAverage").value(3.0))
                .andExpect(jsonPath("$.items[2].ratingAverage").isEmpty())
                .andExpect(jsonPath("$.items[2].ratingCount").value(0))
                .andExpect(jsonPath("$.items[2].location").isEmpty());

        mvc.perform(get(VENUES).param("district", district).param("sort", "ratingAverage,asc"))
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        venueB.toString(), venueA.toString(), venueC.toString())));

        mvc.perform(get(VENUES).param("district", district).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items[*].id").value(contains(venueC.toString())))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void filtersBySportTextRatingAndFeatured() throws Exception {
        mvc.perform(get(VENUES).param("district", district).param("sportId", badminton.toString()))
                .andExpect(jsonPath("$.items[*].id").value(contains(venueA.toString(), venueC.toString())));
        // Môn chỉ có ở sân con bị ẩn thì không tính.
        mvc.perform(get(VENUES).param("district", district).param("sportId", pickleball.toString()))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(VENUES).param("district", district).param("q", "  sân BETA "))
                .andExpect(jsonPath("$.items[*].id").value(contains(venueB.toString())));
        mvc.perform(get(VENUES).param("district", district).param("q", "phố sân gamma"))
                .andExpect(jsonPath("$.items[*].id").value(contains(venueC.toString())));
        mvc.perform(get(VENUES).param("district", district).param("q", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(VENUES).param("district", district).param("minRating", "4"))
                .andExpect(jsonPath("$.items[*].id").value(contains(venueA.toString())));
        mvc.perform(get(VENUES).param("district", district).param("featured", "true"))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(VENUES).param("district", district).param("featured", "false"))
                .andExpect(jsonPath("$.totalElements").value(3));
        // Chưa có bảng giá nên mọi địa điểm có giá 0.
        mvc.perform(get(VENUES).param("district", district).param("maxPrice", "0"))
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get(VENUES).param("district", district).param("minPrice", "1"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void sortsByDistanceWhenLocationIsGiven() throws Exception {
        mvc.perform(get(VENUES).param("district", district).param("sort", "distance,asc")
                        .param("lat", "21.0583").param("lng", "105.8103"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        venueB.toString(), venueA.toString(), venueC.toString())))
                .andExpect(jsonPath("$.items[0].distanceKm").value(0.0))
                // Thành Công – Hồ Tây khoảng 3,8 km theo đường chim bay.
                .andExpect(jsonPath("$.items[1].distanceKm").value(closeTo(3.8, 0.1)))
                .andExpect(jsonPath("$.items[2].distanceKm").isEmpty());
    }

    @Test
    void rejectsInvalidQueryParameters() throws Exception {
        String[][] invalid = {
                {"size", "101"}, {"size", "0"}, {"page", "-1"}, {"sort", "name,asc"}, {"sort", "distance,asc"},
                {"minPrice", "-1"}, {"minRating", "6"}, {"lat", "21"}, {"lng", "105"}, {"sportId", "abc"},
                {"minPrice", "abc"}, {"q", "x".repeat(101)},
        };
        for (String[] param : invalid) {
            mvc.perform(get(VENUES).param(param[0], param[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
        }
        mvc.perform(get(VENUES).param("minPrice", "10").param("maxPrice", "5"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
        mvc.perform(get(VENUES).param("lat", "91").param("lng", "105"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
    }

    @Test
    void showsVenueDetailWithActiveCourtsOnly() throws Exception {
        mvc.perform(get(VENUES + "/{id}", venueA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(venueA.toString()))
                .andExpect(jsonPath("$.name").value("Sân Alpha"))
                .andExpect(jsonPath("$.address").value("Số 1 phố Sân Alpha"))
                .andExpect(jsonPath("$.description").value("Giới thiệu"))
                .andExpect(jsonPath("$.ratingAverage").value(4.5))
                .andExpect(jsonPath("$.ratingCount").value(2))
                .andExpect(jsonPath("$.sports", hasSize(1)))
                .andExpect(jsonPath("$.courts", hasSize(1)))
                .andExpect(jsonPath("$.courts[0].name").value("Sân 1"))
                .andExpect(jsonPath("$.courts[0].sportId").value(badminton.toString()))
                .andExpect(jsonPath("$.courts[0].sportName").value(badmintonName))
                .andExpect(jsonPath("$.courts[0].openingHours", hasSize(2)))
                .andExpect(jsonPath("$.courts[0].openingHours[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.courts[0].openingHours[0].openTime").value("06:00"))
                .andExpect(jsonPath("$.courts[0].openingHours[0].closeTime").value("22:00"))
                .andExpect(jsonPath("$.courts[0].openingHours[0].closed").value(false))
                .andExpect(jsonPath("$.courts[0].openingHours[1].dayOfWeek").value(7))
                .andExpect(jsonPath("$.courts[0].openingHours[1].closed").value(true))
                .andExpect(jsonPath("$.owner.fullName").value("Chủ Sân Alpha"))
                .andExpect(jsonPath("$.owner.phone").value("+84241234567"))
                .andExpect(jsonPath("$.imageUrls", hasSize(0)))
                .andExpect(jsonPath("$.amenities", hasSize(0)))
                .andExpect(jsonPath("$.priceTable", hasSize(0)))
                .andExpect(jsonPath("$.featured").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        mvc.perform(get(VENUES + "/{id}", hiddenVenue))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(get(VENUES + "/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(get(VENUES + "/{id}", "abc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
    }

    @Test
    void showsVenueImagesInOwnerOrderWithoutPrivateFiles() throws Exception {
        String second = image(venueA, "VENUE_IMAGE", 2);
        String cover = image(venueA, "VENUE_IMAGE", 1);
        image(venueA, "OWNER_DOCUMENT", 0);

        mvc.perform(get(VENUES).param("district", district))
                .andExpect(jsonPath("$.items[0].coverImageUrl").value(cover))
                .andExpect(jsonPath("$.items[1].coverImageUrl").isEmpty());
        mvc.perform(get(VENUES + "/{id}", venueA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImageUrl").value(cover))
                .andExpect(jsonPath("$.imageUrls").value(contains(cover, second)));
    }

    private String image(UUID venueId, String purpose, int order) {
        UUID id = UUID.randomUUID();
        String url = "/api/v1/uploads/" + id;
        jdbc.update("""
                insert into files (id, storage_key, original_name, mime_type, purpose, created_at)
                values (?, ?, 'anh.png', 'image/png', ?, current_timestamp)
                """, id, url, purpose);
        jdbc.update("insert into venue_media (venue_id, file_id, display_order) values (?, ?, ?)",
                venueId, id, order);
        return url;
    }

    @Test
    void listsSportsPublicly() throws Exception {
        mvc.perform(get("/api/v1/sports").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(hasItems(
                        badminton.toString(), pickleball.toString(), football.toString())))
                .andExpect(jsonPath("$.items[0].name").isNotEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(100));
        mvc.perform(get("/api/v1/sports").param("size", "101"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
    }
}
