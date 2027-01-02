package com.wangnyeon.global.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@ConditionalOnProperty("wangnyeon.origin-secret")
public class OriginVerifyFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Origin-Verify";

    private static final Set<String> PROBE_PATHS = Set.of("/livez", "/readyz");

    private final byte[] secret;

    public OriginVerifyFilter(@Value("${wangnyeon.origin-secret}") String secret) {
        if (secret.isBlank()) {
            throw new IllegalStateException("wangnyeon.origin-secret이 비어 있습니다.");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        if (PROBE_PATHS.contains(request.getRequestURI())) {
            // 프로브는 서버 안(deploy.sh의 curl localhost)에서만 부른다. 비밀 헤더가 붙어 있으면 CloudFront를 거쳐
            // 밖에서 온 요청이라 숨긴다. CloudFront는 사용자가 같은 이름의 헤더를 보내도 자기 값으로 덮어쓴다.
            if (header != null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if (header == null || !MessageDigest.isEqual(header.getBytes(StandardCharsets.UTF_8), secret)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
