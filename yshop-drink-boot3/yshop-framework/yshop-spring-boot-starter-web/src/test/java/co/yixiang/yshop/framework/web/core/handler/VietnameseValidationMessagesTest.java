package co.yixiang.yshop.framework.web.core.handler;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.Length;
import org.hibernate.validator.constraints.Range;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.beanvalidation.LocaleContextMessageInterpolator;

import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VietnameseValidationMessagesTest {

    private final Locale serverLocale = Locale.getDefault();

    record Sample(@NotBlank String token, @NotEmpty List<String> items, @NotNull Long id,
                  @Size(max = 40) String label, @Size(min = 43, max = 43) String code, @Size(min = 2) String name,
                  @Positive @Max(999) Integer quantity, @PositiveOrZero Integer attempt,
                  @Pattern(regexp = "PAID|UNPAID") String status, @Email String email,
                  @Length(min = 4, max = 16) String password, @Range(min = 1, max = 5) Integer stars,
                  @DecimalMax("10") BigDecimal fee, @DecimalMax(value = "10", inclusive = false) BigDecimal rate) {}

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(serverLocale);
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void answersInVietnameseWhateverTheRequestOrTheServerSpeaks() {
        var broken = new Sample(" ", List.of(), null, "x".repeat(41), "ngắn", "x", 1000, -1, "paid", "sai",
                "abc", 6, new BigDecimal("11"), BigDecimal.TEN);
        var expected = new TreeMap<>(Map.ofEntries(
                Map.entry("token", "không được để trống"), Map.entry("items", "không được để trống"),
                Map.entry("id", "không được để trống"), Map.entry("label", "phải có độ dài tối đa 40"),
                Map.entry("code", "phải có độ dài từ 43 đến 43"), Map.entry("name", "phải có độ dài tối thiểu 2"),
                Map.entry("quantity", "phải nhỏ hơn hoặc bằng 999"), Map.entry("attempt", "phải lớn hơn hoặc bằng 0"),
                Map.entry("status", "không đúng định dạng"), Map.entry("email", "phải là địa chỉ email hợp lệ"),
                Map.entry("password", "phải có độ dài từ 4 đến 16"), Map.entry("stars", "phải từ 1 đến 5"),
                Map.entry("fee", "phải nhỏ hơn hoặc bằng 10"), Map.entry("rate", "phải nhỏ hơn 10")));
        for (Locale server : List.of(Locale.US, Locale.SIMPLIFIED_CHINESE, new Locale("vi", "VN"))) {
            for (Locale request : List.of(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE, Locale.JAPAN, new Locale("vi"))) {
                Locale.setDefault(server);
                LocaleContextHolder.setLocale(request);
                assertEquals(expected, messages(validator(), broken), "server " + server + ", request " + request);
            }
        }
    }

    @Test
    void coversEveryStandardConstraintOfTheLibrary() throws Exception {
        Properties library = load("org/hibernate/validator/ValidationMessages.properties");
        Properties vietnamese = load("ValidationMessages.properties");
        var missing = library.stringPropertyNames().stream()
                .filter(key -> key.startsWith("jakarta.validation.constraints.") && !vietnamese.containsKey(key))
                .sorted().toList();
        assertEquals(List.of(), missing);
        for (String key : vietnamese.stringPropertyNames()) {
            assertTrue(library.containsKey(key), key + " không phải khóa của thư viện");
            assertTrue(!vietnamese.getProperty(key).equals(library.getProperty(key)), key + " chưa dịch");
        }
    }

    /** Dựng như Spring: lớp bọc theo ngôn ngữ của yêu cầu nằm ngoài, lớp ép tiếng Việt thay nó trong cấu hình. */
    private static Validator validator() {
        var configuration = Validation.byDefaultProvider().configure();
        configuration.messageInterpolator(new LocaleContextMessageInterpolator(configuration.getDefaultMessageInterpolator()));
        configuration.messageInterpolator(new VietnameseMessageInterpolator(configuration.getDefaultMessageInterpolator()));
        return configuration.buildValidatorFactory().getValidator();
    }

    private static Map<String, String> messages(Validator validator, Object bean) {
        return validator.validate(bean).stream().collect(Collectors.toMap(
                violation -> violation.getPropertyPath().toString(), ConstraintViolation::getMessage, (a, b) -> a, TreeMap::new));
    }

    private static Properties load(String resource) throws Exception {
        Properties properties = new Properties();
        try (var stream = VietnameseValidationMessagesTest.class.getClassLoader().getResourceAsStream(resource)) {
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
