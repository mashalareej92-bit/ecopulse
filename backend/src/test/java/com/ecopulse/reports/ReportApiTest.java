package com.ecopulse.reports;

import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test") // photos go to a random folder under java.io.tmpdir (application-test.yml)
@Transactional          // every test rolls back
class ReportApiTest {

    private static final String DEVICE = "55555555-5555-5555-5555-555555555555";
    private static final String HEADER = "X-Device-Id";
    private static final String URL = "/api/v1/reports";
    private static final String DESCRIPTION = "Thick black smoke from a burning tyre pile";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PollutionReportRepository reportRepository;
    @Autowired private PhotoStorage photoStorage;

    private User user;

    @BeforeEach
    void createUser() {
        user = userRepository.save(new User(DEVICE));
    }

    // ---------- helpers ----------

    /** Islamabad smoke report: a valid body each test can change one field of. */
    private static Map<String, Object> validData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("category", "SMOKE");
        data.put("description", DESCRIPTION);
        data.put("latitude", 33.6844);
        data.put("longitude", 73.0479);
        return data;
    }

    private MockMultipartFile dataPart(Map<String, Object> data) throws IOException {
        return new MockMultipartFile("data", "", "application/json", objectMapper.writeValueAsBytes(data));
    }

    private static MockMultipartFile photoPart(byte[] bytes, String fileName, String contentType) {
        return new MockMultipartFile("photo", fileName, contentType, bytes);
    }

    private ResultActions submit(Map<String, Object> data, MockMultipartFile photo) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(URL).file(dataPart(data));
        if (photo != null) request.file(photo);
        return mvc.perform(request.header(HEADER, DEVICE));
    }

    /** A real, tiny image written by the JDK's ImageIO ("png" or "jpg"). */
    private static byte[] image(String format) throws IOException {
        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, 0x2E6B34);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private long idOf(ResultActions result) throws Exception {
        JsonNode json = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private PollutionReport report(String description, double lat, double lon, Duration ago) {
        return reportRepository.save(new PollutionReport(user, ReportCategory.SMOKE, description,
                BigDecimal.valueOf(lat).setScale(6, RoundingMode.HALF_UP),
                BigDecimal.valueOf(lon).setScale(6, RoundingMode.HALF_UP),
                null, Instant.now().minus(ago).truncatedTo(ChronoUnit.MICROS)));
    }

    // ---------- M1 POST /reports ----------

    @Test
    void create_withoutPhoto_returns201InContractShape() throws Exception {
        ResultActions result = submit(validData(), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.category").value("SMOKE"))
                .andExpect(jsonPath("$.description").value(DESCRIPTION))
                .andExpect(jsonPath("$.latitude").value(33.6844))
                .andExpect(jsonPath("$.longitude").value(73.0479))
                .andExpect(jsonPath("$.hasPhoto").value(false))
                .andExpect(jsonPath("$.reporterName").value("Anonymous"))
                .andExpect(jsonPath("$.createdAt").value(notNullValue()));

        PollutionReport saved = reportRepository.findWithUserById(idOf(result)).orElseThrow();
        assertEquals(user.getId(), saved.getUser().getId());
        assertNull(saved.getPhotoPath());
    }

    @ParameterizedTest(name = "{0} as {1}")
    @CsvSource({"png,image/png", "jpg,image/jpeg"})
    void create_withRealPhoto_thenM4ReturnsSameBytes(String format, String expectedType) throws Exception {
        byte[] bytes = image(format);

        long id = idOf(submit(validData(), photoPart(bytes, "photo." + format, expectedType))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasPhoto").value(true)));

        byte[] served = mvc.perform(get(URL + "/" + id + "/photo").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(content().contentType(expectedType))
                .andExpect(header().longValue("Content-Length", bytes.length))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(bytes, served);
    }

    @Test
    void create_storedNameIsRandom_notTheClientFileName() throws Exception {
        long id = idOf(submit(validData(), photoPart(image("png"), "../../etc/evil.png", "image/png"))
                .andExpect(status().isCreated()));

        String stored = reportRepository.findById(id).orElseThrow().getPhotoPath();
        assertEquals(true, stored.matches("[0-9a-f-]{36}\\.png"), stored);
    }

    @Test
    void create_textFileRenamedPng_returns415() throws Exception {
        long before = reportRepository.count();
        byte[] text = "this is not an image, just text".getBytes(StandardCharsets.UTF_8);

        submit(validData(), photoPart(text, "fake.png", "image/png"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_FILE_TYPE"))
                .andExpect(jsonPath("$.path").value(URL));

        assertEquals(before, reportRepository.count());
    }

    @Test
    void create_gifIsRejected_evenThoughItIsAnImage() throws Exception {
        byte[] gif = "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.ISO_8859_1);
        submit(validData(), photoPart(gif, "a.gif", "image/gif"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_FILE_TYPE"));
    }

    @Test
    void create_pngBytesDeclaredAsGif_isDecidedByTheBytes() throws Exception {
        long id = idOf(submit(validData(), photoPart(image("png"), "photo.gif", "image/gif"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasPhoto").value(true)));

        mvc.perform(get(URL + "/" + id + "/photo").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void create_emptyPhotoPart_countsAsNoPhoto() throws Exception {
        submit(validData(), photoPart(new byte[0], "", "application/octet-stream"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasPhoto").value(false));
    }

    @Test
    void create_photoOver5MB_returns413() throws Exception {
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(image("png"), 0, big, 0, 8); // a PNG signature, so only the size is wrong

        submit(validData(), photoPart(big, "big.png", "image/png"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error").value("FILE_TOO_LARGE"));
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("description", "too short"),       // 9 characters
                Arguments.of("description", "x".repeat(1001)),
                Arguments.of("description", null),
                Arguments.of("latitude", 91),
                Arguments.of("latitude", -91),
                Arguments.of("longitude", 181),
                Arguments.of("category", "FIRE"),
                Arguments.of("category", "smoke"),
                Arguments.of("category", null));
    }

    @ParameterizedTest(name = "{0}={1} -> 400")
    @MethodSource("invalidFields")
    void create_invalidField_returns400NamingIt(String field, Object value) throws Exception {
        Map<String, Object> data = validData();
        data.put(field, value);

        submit(data, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void create_descriptionOfExactly10And1000Chars_isAccepted() throws Exception {
        for (String d : new String[]{"x".repeat(10), "x".repeat(1000)}) {
            Map<String, Object> data = validData();
            data.put("description", d);
            submit(data, null).andExpect(status().isCreated());
        }
    }

    @Test
    void create_missingDataPart_returns400() throws Exception {
        mvc.perform(multipart(URL).file(photoPart(image("png"), "p.png", "image/png")).header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("data"));
    }

    @Test
    void create_dataPartNotJson_returns415UnsupportedMediaType() throws Exception {
        MockMultipartFile textData = new MockMultipartFile("data", "", "text/plain",
                objectMapper.writeValueAsBytes(validData()));
        mvc.perform(multipart(URL).file(textData).header(HEADER, DEVICE))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void create_missingHeader_isReportedBeforeValidation() throws Exception {
        Map<String, Object> data = validData();
        data.put("latitude", 91); // invalid on purpose: the header error must still win

        mvc.perform(multipart(URL).file(dataPart(data)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void reporterName_isDisplayNameWhenSet() throws Exception {
        user.updateSettings("Green Neighbour", null, user.getPm25Threshold(), user.getPm10Threshold(), true);
        userRepository.save(user);

        long id = idOf(submit(validData(), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reporterName").value("Green Neighbour")));

        // Another device reading it sees the same reporter name.
        mvc.perform(get(URL + "/" + id).header(HEADER, "66666666-6666-6666-6666-666666666666"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reporterName").value("Green Neighbour"));
    }

    // ---------- M2 GET /reports ----------

    @Test
    void list_default30Days_newestFirst() throws Exception {
        PollutionReport twoDays = report("Two days old report", 33.68, 73.04, Duration.ofDays(2));
        report("Forty days old report", 33.68, 73.04, Duration.ofDays(40));
        PollutionReport oneHour = report("One hour old report", 33.68, 73.04, Duration.ofHours(1));
        PollutionReport tenDays = report("Ten days old report", 33.68, 73.04, Duration.ofDays(10));

        mvc.perform(get(URL).header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(oneHour.getId()))
                .andExpect(jsonPath("$[1].id").value(twoDays.getId()))
                .andExpect(jsonPath("$[2].id").value(tenDays.getId()))
                .andExpect(jsonPath("$[0].reporterName").value("Anonymous"));
    }

    @Test
    void list_daysWidensTheWindow() throws Exception {
        report("Forty days old report", 33.68, 73.04, Duration.ofDays(40));
        report("One hour old report", 33.68, 73.04, Duration.ofHours(1));

        mvc.perform(get(URL).header(HEADER, DEVICE).param("days", "60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(URL).header(HEADER, DEVICE).param("days", "1"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void list_boundsKeepOnlyReportsInsideTheBox_edgesIncluded() throws Exception {
        PollutionReport islamabad = report("Islamabad smoke report", 33.6844, 73.0479, Duration.ofHours(1));
        PollutionReport onEdge = report("Report exactly on the box edge", 33.5, 73.0, Duration.ofHours(2));
        report("Karachi smoke report here", 24.8607, 67.0011, Duration.ofHours(1));

        mvc.perform(get(URL).header(HEADER, DEVICE)
                        .param("minLat", "33.5").param("maxLat", "34")
                        .param("minLon", "73").param("maxLon", "73.5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(islamabad.getId()))
                .andExpect(jsonPath("$[1].id").value(onEdge.getId()));
    }

    @ParameterizedTest(name = "only {0} given -> missing {1}")
    @CsvSource({"minLat,maxLat", "maxLat,minLat", "minLon,minLat", "maxLon,minLat"})
    void list_partialBounds_returns400NamingAMissingBound(String given, String firstMissing) throws Exception {
        mvc.perform(get(URL).header(HEADER, DEVICE).param(given, "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(firstMissing));
    }

    @Test
    void list_threeOfFourBounds_returns400() throws Exception {
        mvc.perform(get(URL).header(HEADER, DEVICE)
                        .param("minLat", "33").param("maxLat", "34").param("minLon", "73"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("maxLon"));
    }

    @ParameterizedTest(name = "{0}..{1} / {2}..{3} -> {4}")
    @CsvSource({"34,33,73,74,minLat", "33,34,74,73,minLon"})
    void list_minGreaterThanMax_returns400(String minLat, String maxLat, String minLon, String maxLon,
                                           String field) throws Exception {
        mvc.perform(get(URL).header(HEADER, DEVICE)
                        .param("minLat", minLat).param("maxLat", maxLat)
                        .param("minLon", minLon).param("maxLon", maxLon))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void list_boundOutOfRange_returns400() throws Exception {
        mvc.perform(get(URL).header(HEADER, DEVICE)
                        .param("minLat", "-91").param("maxLat", "0").param("minLon", "0").param("maxLon", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("minLat"));
    }

    @ParameterizedTest(name = "days={0} -> {1}")
    @CsvSource({"0,400", "1,200", "365,200", "366,400", "abc,400"})
    void list_daysBoundaries(String days, int expectedStatus) throws Exception {
        ResultActions result = mvc.perform(get(URL).header(HEADER, DEVICE).param("days", days))
                .andExpect(status().is(expectedStatus));
        if (expectedStatus == 400) {
            result.andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("days"));
        }
    }

    @Test
    void list_isCappedAt500() throws Exception {
        List<PollutionReport> many = new ArrayList<>();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        BigDecimal lat = new BigDecimal("33.684400");
        BigDecimal lon = new BigDecimal("73.047900");
        for (int i = 0; i < ReportService.MAX_LIST_SIZE + 1; i++) {
            many.add(new PollutionReport(user, ReportCategory.OTHER, "Bulk report number " + i, lat, lon, null,
                    now.minusSeconds(i)));
        }
        reportRepository.saveAll(many);

        mvc.perform(get(URL).header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(500))
                .andExpect(jsonPath("$[0].description").value("Bulk report number 0"));
    }

    @Test
    void list_missingHeader_returns400() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    // ---------- M3 GET /reports/{id} ----------

    @Test
    void get_found_matchesWhatM1Returned() throws Exception {
        String created = submit(validData(), null).andReturn().getResponse().getContentAsString();
        JsonNode m1 = objectMapper.readTree(created);

        String fetched = mvc.perform(get(URL + "/" + m1.get("id").asLong()).header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertEquals(m1, objectMapper.readTree(fetched));
    }

    @Test
    void get_unknownId_returns404() throws Exception {
        mvc.perform(get(URL + "/999999").header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ---------- M4 GET /reports/{id}/photo ----------

    @Test
    void photo_reportWithoutPhoto_returns404() throws Exception {
        long id = idOf(submit(validData(), null));
        mvc.perform(get(URL + "/" + id + "/photo").header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void photo_unknownReport_returns404() throws Exception {
        mvc.perform(get(URL + "/999999/photo").header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void photo_fileMissingOnDisk_returns404() throws Exception {
        long id = idOf(submit(validData(), photoPart(image("jpg"), "p.jpg", "image/jpeg")));
        photoStorage.delete(reportRepository.findById(id).orElseThrow().getPhotoPath());

        mvc.perform(get(URL + "/" + id + "/photo").header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
