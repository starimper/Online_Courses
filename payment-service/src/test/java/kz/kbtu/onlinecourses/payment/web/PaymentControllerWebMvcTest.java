package kz.kbtu.onlinecourses.payment.web;

import kz.kbtu.onlinecourses.common.web.ApiExceptionHandler;
import kz.kbtu.onlinecourses.payment.app.CurrentUser;
import kz.kbtu.onlinecourses.payment.app.PaymentProcessingService;
import kz.kbtu.onlinecourses.payment.app.PaymentQueryService;
import kz.kbtu.onlinecourses.payment.domain.*;
import kz.kbtu.onlinecourses.payment.infra.config.PaymentSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PaymentController.class)
@Import({PaymentApiMapper.class, PaymentExceptionHandler.class, ApiExceptionHandler.class,
        PaymentSecurityConfig.class, PaymentControllerWebMvcTest.TestSecurityConfig.class})
class PaymentControllerWebMvcTest {

    private static final UUID STUDENT_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @TestConfiguration
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain testChain(HttpSecurity http) throws Exception {
            return http.csrf(c -> c.disable())
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(o -> o.jwt(j -> { }))
                    .build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> { throw new BadJwtException("not used in tests"); };
        }
    }

    @Autowired MockMvc mvc;
    @MockitoBean PaymentQueryService queries;
    @MockitoBean PaymentProcessingService processing;

    private RequestPostProcessor student() {
        return jwt().jwt(j -> j.subject(STUDENT_ID.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"));
    }

    private RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject(ADMIN_ID.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private Payment completedPayment() {
        Payment p = Payment.startFor(UUID.randomUUID(), Instant.now());
        p.recordIntent(STUDENT_ID, new Money(new BigDecimal("100.00"), "KZT"), "pm_test_ok");
        p.markSeatReserved();
        p.recordAttempt(AttemptOutcome.APPROVED, null, Instant.now());
        return p;
    }

    @Test
    void noToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownPayment_returns200() throws Exception {
        when(queries.get(eq(PAYMENT_ID), any(CurrentUser.class))).thenReturn(completedPayment());

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID).with(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.studentId").value(STUDENT_ID.toString()));
    }

    @Test
    void foreignPayment_returns403() throws Exception {
        when(queries.get(eq(PAYMENT_ID), any())).thenThrow(new PaymentAccessDeniedException("not yours"));

        mvc.perform(get("/api/v1/payments/{id}", PAYMENT_ID).with(student()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    void myPayments_asStudent_returns200() throws Exception {
        when(queries.my(any(), any())).thenReturn(new PageImpl<>(List.of(completedPayment())));

        mvc.perform(get("/api/v1/payments/my").with(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void search_asStudent_returns403() throws Exception {
        mvc.perform(get("/api/v1/payments").with(student()))
                .andExpect(status().isForbidden());
    }

    @Test
    void refund_asAdmin_returns204() throws Exception {
        mvc.perform(post("/api/v1/payments/{id}/refund", PAYMENT_ID).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Student asked\"}"))
                .andExpect(status().isNoContent());

        verify(processing).refund(eq(PAYMENT_ID), eq("Student asked"), any());
    }

    @Test
    void refund_blankReason_returns400() throws Exception {
        mvc.perform(post("/api/v1/payments/{id}/refund", PAYMENT_ID).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(processing);
    }

    @Test
    void refund_notCompleted_returns409() throws Exception {
        doThrow(new PaymentConflictException("not completed"))
                .when(processing).refund(eq(PAYMENT_ID), anyString(), any());

        mvc.perform(post("/api/v1/payments/{id}/refund", PAYMENT_ID).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"any\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void refund_asStudent_returns403() throws Exception {
        mvc.perform(post("/api/v1/payments/{id}/refund", PAYMENT_ID).with(student())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"any\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(processing);
    }
}