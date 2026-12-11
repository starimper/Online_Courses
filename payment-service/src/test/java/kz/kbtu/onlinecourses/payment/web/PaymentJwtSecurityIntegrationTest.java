package kz.kbtu.onlinecourses.payment.web;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.common.web.StarterSecurityConfiguration;
import kz.kbtu.onlinecourses.common.web.security.SharedJwtSecurityAutoConfiguration;
import kz.kbtu.onlinecourses.payment.app.PaymentProcessingService;
import kz.kbtu.onlinecourses.payment.app.PaymentQueryService;
import kz.kbtu.onlinecourses.payment.domain.Payment;
import kz.kbtu.onlinecourses.payment.domain.PaymentRepository;
import kz.kbtu.onlinecourses.payment.domain.PaymentStatus;
import kz.kbtu.onlinecourses.payment.domain.Money;
import kz.kbtu.onlinecourses.payment.domain.PaymentFilter;
import kz.kbtu.onlinecourses.payment.infra.config.PaymentSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import({
        PaymentApiMapper.class,
        PaymentExceptionHandler.class,
        ApiExceptionHandler.class,
        PaymentSecurityConfig.class,
        PaymentQueryService.class
})
@ImportAutoConfiguration({
        SharedJwtSecurityAutoConfiguration.class,
        StarterSecurityConfiguration.class
})
@TestPropertySource(properties = {
        "JWT_SECRET=012345678901234567890123456789012345678901234567",
        "app.jwt.issuer=online-courses-identity"
})
class PaymentJwtSecurityIntegrationTest {

    private static final String SECRET = "012345678901234567890123456789012345678901234567";
    private static final String ISSUER = "online-courses-identity";
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PaymentRepository payments;

    @MockitoBean
    private PaymentProcessingService processing;

    @Test
    void studentJwtCanListOwnPayments() throws Exception {
        when(payments.findByStudentId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(completedPayment())));

        mvc.perform(get("/api/v1/payments/my")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, OWNER_ID, List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedTeacherCanReadOwnedPayment() throws Exception {
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(completedPayment()));

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, OWNER_ID, List.of("TEACHER"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isOk());
    }

    @Test
    void anotherStudentCannotReadPayment() throws Exception {
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(completedPayment()));

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanReadAnotherStudentsPayment() throws Exception {
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(completedPayment()));

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("ADMIN"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isOk());
    }

    @Test
    void adminJwtCanSearchPayments() throws Exception {
        when(payments.search(any(PaymentFilter.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(completedPayment())));

        mvc.perform(get("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, UUID.randomUUID(), List.of("ADMIN"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isOk());
    }

    @Test
    void studentJwtCannotSearchPayments() throws Exception {
        mvc.perform(get("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, OWNER_ID, List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotRefundPayment() throws Exception {
        mvc.perform(post("/api/v1/payments/{id}/refund", PAYMENT_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(
                                SECRET, ISSUER, OWNER_ID, List.of("STUDENT"),
                                Instant.now().plusSeconds(300), Instant.now()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"duplicate payment\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingAuthorizationGetsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidJwtVariantsGetUnauthorized() throws Exception {
        Instant now = Instant.now();
        List<String> invalidTokens = List.of(
                "Bearer not-a-jwt",
                bearerToken("different-test-secret-that-is-at-least-32-bytes-long", ISSUER,
                        OWNER_ID, List.of("STUDENT"), now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of("STUDENT"),
                        now.minusSeconds(120), now.minusSeconds(300)),
                bearerToken(SECRET, "wrong-issuer", OWNER_ID, List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of("STUDENT"), null, now),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of("STUDENT"),
                        now.plusSeconds(300), null),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of(),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of("STUDENT", 17),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, null, List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, " ", List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerTokenWithSubject(SECRET, ISSUER, "not-a-uuid", List.of("STUDENT"),
                        now.plusSeconds(300), now),
                bearerToken(SECRET, ISSUER, OWNER_ID, List.of("SUPERUSER"),
                        now.plusSeconds(300), now)
        );

        for (String token : invalidTokens) {
            mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID)
                            .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isUnauthorized());
        }
    }

    private Payment completedPayment() {
        return Payment.restore(PAYMENT_ID, UUID.randomUUID(), OWNER_ID,
                new Money(new BigDecimal("100.00"), "KZT"), "pm_test_ok",
                PaymentStatus.COMPLETED, true, true, null, 0L, Instant.now(), List.of());
    }

    private String bearerToken(
            String secret,
            String issuer,
            UUID subject,
            List<?> roles,
            Instant expiresAt,
            Instant issuedAt
    ) throws Exception {
        return bearerTokenWithSubject(secret, issuer, subject.toString(), roles, expiresAt, issuedAt);
    }

    private String bearerTokenWithSubject(
            String secret,
            String issuer,
            String subject,
            List<?> roles,
            Instant expiresAt,
            Instant issuedAt
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .claim("username", "integration-test")
                .claim("roles", roles);
        if (subject != null) {
            claims.subject(subject);
        }
        if (expiresAt != null) {
            claims.expirationTime(Date.from(expiresAt));
        }
        if (issuedAt != null) {
            claims.issueTime(Date.from(issuedAt));
        }

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return "Bearer " + jwt.serialize();
    }
}
