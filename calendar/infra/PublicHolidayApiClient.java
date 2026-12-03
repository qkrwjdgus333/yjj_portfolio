package com.hkcmc.yeonjije_reservation.calendar.infra;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.DefaultUriBuilderFactory.EncodingMode;

import com.hkcmc.yeonjije_reservation.calendar.application.Holiday;
import com.hkcmc.yeonjije_reservation.calendar.application.HolidayFetchException;
import com.hkcmc.yeonjije_reservation.calendar.application.HolidaySource;
import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDay;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 공공데이터포털 한국천문연구원 특일 정보 getRestDeInfo로 한 달치 공휴일을 받는다 (아래 함정 1~5: 응답 모양, 건수, 키 인코딩, XML 오류, 타임아웃) 이거 나중에 키 바뀌면 다른 사람이 발급 받아주셔야 해요 28년까지인가 밖에 안되었어가지고!
@Slf4j
public class PublicHolidayApiClient implements HolidaySource {

    // 함정 2: numOfRows 기본값이 10이라 항상 100으로 (한 달 공휴일은 100건을 넘지 않는다)
    static final int ROWS = 100;
    private static final String QUERY = "?serviceKey={serviceKey}&solYear={year}&solMonth={month}"
            + "&numOfRows={rows}&pageNo=1&_type=json";
    private static final String SUCCESS = "00";
    private static final DateTimeFormatter LOCDATE = DateTimeFormatter.BASIC_ISO_DATE; // 20261225
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int MAX_MESSAGE_LENGTH = 100;

    private final RestClient restClient;
    private final String serviceKey;
    private final boolean configured;

    // 타임아웃은 builder에 미리 넣어서 받는다 (HolidayApiConfig). 테스트는 가짜 서버를 붙인 builder를 넘긴다
    PublicHolidayApiClient(HolidayApiProperties properties, RestClient.Builder builder) {
        // 키 인코딩: Decoding 키의 +·/·=를 값으로 보고 인코딩한다 (+가 그대로 가면 서버가 공백으로 읽어 인증 오류)
        // 키는 반드시 URI 변수({serviceKey})로 넘긴다. 주소 문자열에 직접 붙이면 +가 인코딩되지 않는다
        // (지금 Spring 기본 모드도 변수 값은 인코딩하지만, 의도를 드러내려고 VALUES_ONLY로 적어 둔다)
        DefaultUriBuilderFactory uriFactory = new DefaultUriBuilderFactory(properties.baseUrl());
        uriFactory.setEncodingMode(EncodingMode.VALUES_ONLY);
        this.restClient = builder.uriBuilderFactory(uriFactory).build();
        this.serviceKey = properties.serviceKey();
        this.configured = properties.hasServiceKey();
    }

    @Override
    public boolean isConfigured() {
        return configured;
    }

    @Override
    public List<Holiday> fetchMonth(YearMonth month) {
        JsonNode root = parse(month, request(month));
        try {
            return holidaysOf(month, root);
        } catch (HolidayFetchException e) {
            throw e;
        } catch (RuntimeException e) {
            // 예상 못 한 모양 (칸이 객체라 Jackson이 값으로 못 읽는 경우 등). 그 달은 건드리지 않기!
            throw new HolidayFetchException(month, "응답 해석 실패 (" + e.getClass().getSimpleName() + ")");
        }
    }

    private List<Holiday> holidaysOf(YearMonth month, JsonNode root) {
        JsonNode body = successBody(month, root);
        List<JsonNode> items = items(month, body.path("items"));

        // 덜 받았으면(잘린 응답) 그 달은 실패로 본다. 그대로 반영하면 못 받은 공휴일이 해제돼 예약이 받아진다
        // 더 받은 건 지울 일이 없으니 경고만
        int totalCount = totalCount(month, body.path("totalCount"));
        if (items.size() < totalCount) {
            throw new HolidayFetchException(month, "응답 건수 부족 (받은 건수=" + items.size() + ", totalCount=" + totalCount + ")");
        }
        if (items.size() > totalCount) {
            log.warn("공휴일 응답 건수가 전체 건수보다 많음: month={}, 받은 건수={}, totalCount={}",
                    month, items.size(), totalCount);
        }

        List<Holiday> holidays = new ArrayList<>();
        for (JsonNode item : items) {
            // Y/N이 아니면(없음 포함) 공휴일인지 몰라 그 달을 건드리지 않는다. 그냥 넘기면 그 공휴일이 해제된다
            String isHoliday = text(item.path("isHoliday"));
            if (!"Y".equals(isHoliday) && !"N".equals(isHoliday)) {
                throw new HolidayFetchException(month, "isHoliday가 Y/N이 아님");
            }
            if ("Y".equals(isHoliday)) {
                holidays.add(new Holiday(locdate(month, item), dateName(month, item)));
            }
        }
        return holidays;
    }

    private String request(YearMonth month) {
        try {
            return restClient.get()
                    .uri(QUERY, Map.of("serviceKey", serviceKey, "year", month.getYear(),
                            "month", "%02d".formatted(month.getMonthValue()), "rows", ROWS))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            throw new HolidayFetchException(month, "HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            // 연결 실패·타임아웃. 문구에 요청 주소(서비스 키 포함)가 들어 있어 예외 종류만 남긴다
            throw new HolidayFetchException(month, "연결 실패 (" + e.getClass().getSimpleName() + ")");
        }
    }

    // 오류가 HTTP 200 + XML 본문으로 오기도 한다 → JSON이 아니면 실패 +예외처리 빡세다 빡세
    private static JsonNode parse(YearMonth month, String body) {
        if (body == null || body.isBlank()) {
            throw new HolidayFetchException(month, "빈 응답");
        }
        try {
            return JSON.readTree(body);
        } catch (JacksonException e) {
            throw new HolidayFetchException(month, "JSON이 아닌 응답");
        }
    }

    private static JsonNode successBody(YearMonth month, JsonNode root) {
        JsonNode response = root.path("response");
        String resultCode = Objects.toString(text(response.path("header").path("resultCode")), "");
        if (!SUCCESS.equals(resultCode)) {
            throw new HolidayFetchException(month, "resultCode=" + safe(resultCode) + ", resultMsg="
                    + safe(text(response.path("header").path("resultMsg"))));
        }
        JsonNode body = response.path("body");
        if (!body.isObject()) {
            throw new HolidayFetchException(month, "응답에 body가 없음");
        }
        return body;
    }

    // item이 여러 건이면 배열, 1건이면 객체, 0건이면 items가 ""
    private static List<JsonNode> items(YearMonth month, JsonNode items) {
        List<JsonNode> result = new ArrayList<>();
        if (items.isString() && items.asString().isBlank()) {
            return result;
        }
        JsonNode item = items.path("item");
        if (item.isArray()) {
            item.forEach(result::add);
        } else if (item.isObject()) {
            result.add(item);
        } else {
            throw new HolidayFetchException(month, "items 형식이 다름");
        }
        return result;
    }

    // 숫자로 오지만 문자열("3")이어도 받는다. 없거나 숫자가 아니면 몇 건이 와야 하는지 몰라 실패로 본다
    private static int totalCount(YearMonth month, JsonNode node) {
        if (node.isIntegralNumber()) {
            return node.intValue();
        }
        if (node.isString() && node.asString().strip().matches("\\d{1,4}")) {
            return Integer.parseInt(node.asString().strip());
        }
        throw new HolidayFetchException(month, "totalCount가 없거나 숫자가 아님");
    }

    // locdate는 숫자(20261225)로 오지만 문자열이어도 받는다. 요청한 달이 아니면 형식 오류로 본다
    private static LocalDate locdate(YearMonth month, JsonNode item) {
        try {
            String locdate = text(item.path("locdate"));
            if (locdate == null) {
                throw new HolidayFetchException(month, "locdate가 없음");
            }
            LocalDate date = LocalDate.parse(locdate, LOCDATE);
            if (!YearMonth.from(date).equals(month)) {
                throw new HolidayFetchException(month, "요청한 달이 아닌 날짜 " + date);
            }
            return date;
        } catch (DateTimeParseException e) {
            throw new HolidayFetchException(month, "locdate 형식이 다름");
        }
    }

    // 이름이 없으면 형식 오류. 50자(holiday_name 컬럼)를 넘으면 잘라서 저장한다
    // (넘는 채로 저장하면 그 달 반영이 매일 DB 오류로 실패해, 새 임시공휴일도 못 들어간다)
    private static String dateName(YearMonth month, JsonNode item) {
        String name = text(item.path("dateName"));
        if (name == null || name.isBlank()) {
            throw new HolidayFetchException(month, "dateName이 없음");
        }
        name = name.strip();
        if (name.length() > CalendarDay.HOLIDAY_NAME_MAX_LENGTH) {
            log.warn("공휴일 이름이 {}자를 넘어 잘라서 저장: month={}", CalendarDay.HOLIDAY_NAME_MAX_LENGTH, month);
            name = name.substring(0, CalendarDay.HOLIDAY_NAME_MAX_LENGTH);
        }
        return name;
    }

    // 문자열·숫자·불리언 칸만 값으로 읽는다. 없음·null·객체·배열이면 null
    private static String text(JsonNode node) {
        if (node.isString() || node.isNumber() || node.isBoolean()) {
            return node.asString();
        }
        return null;
    }

    // 외부 응답 문구를 예외 문구(→ 로그)에 넣을 때: 줄바꿈 등 제어 문자를 지우고 100자로 자른다
    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replaceAll("\\p{Cntrl}", " ").strip();
        return cleaned.length() > MAX_MESSAGE_LENGTH ? cleaned.substring(0, MAX_MESSAGE_LENGTH) : cleaned;
    }
}
