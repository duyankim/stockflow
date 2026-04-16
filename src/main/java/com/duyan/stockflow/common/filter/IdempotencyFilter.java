package com.duyan.stockflow.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Idempotency Key 기반 중복 요청 방지 필터
 *
 * 처리 흐름:
 *   1. POST 요청 + Idempotency-Key 헤더 확인
 *   2. Redis에 캐시 존재 시 → DB 조회 없이 캐시 응답 즉시 반환 (X-Idempotent-Replayed: true)
 *   3. 캐시 없으면 → 요청 처리 후 결과를 Redis에 TTL 24h로 저장
 *
 * 왜 Redis인가?
 *   DB에 저장하면 주문 처리 전 매번 DB 조회 발생 → 부하 증가.
 *   Redis를 1차 저장소로, DB UNIQUE 제약을 2차 안전망으로 활용.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {

    // StringRedisTemplate 은 Spring Boot 자동 구성으로 제공 (String 직렬화 기본 설정)
    private final StringRedisTemplate stringRedisTemplate;

    private static final String KEY_PREFIX = "idempotency:";
    private static final Duration TTL = Duration.ofHours(24);
    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REPLAYED_HEADER = "X-Idempotent-Replayed";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws IOException, ServletException {

        // POST 요청 + 헤더 있을 때만 멱등성 처리
        String idempotencyKey = request.getHeader(IDEMPOTENCY_HEADER);
        if (!HttpMethod.POST.matches(request.getMethod()) || idempotencyKey == null || idempotencyKey.isBlank()) {
            chain.doFilter(request, response);
            return;
        }

        String redisKey = KEY_PREFIX + idempotencyKey;
        String cachedResponse = stringRedisTemplate.opsForValue().get(redisKey);

        if (cachedResponse != null) {
            // 중복 요청 — 캐시된 응답 즉시 반환
            log.info("[Idempotency] 중복 요청 감지 key={}", idempotencyKey);
            response.setHeader(REPLAYED_HEADER, "true");
            response.setContentType("application/json;charset=UTF-8");
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(cachedResponse);
            return;
        }

        // 신규 요청 — 처리 후 응답 캐싱
        CachingResponseWrapper responseWrapper = new CachingResponseWrapper(response);
        chain.doFilter(request, responseWrapper);

        String responseBody = responseWrapper.getBody();

        // 성공 응답(2xx)만 캐싱
        int status = responseWrapper.getStatus();
        if (status >= 200 && status < 300) {
            stringRedisTemplate.opsForValue().set(redisKey, responseBody, TTL);
            log.info("[Idempotency] 응답 캐싱 key={}, status={}", idempotencyKey, status);
        }

        // 실제 응답 스트림으로 복사
        response.setContentType(responseWrapper.getContentType());
        response.setStatus(status);
        responseWrapper.copyBodyToResponse();
    }
}
