package com.hkcmc.yeonjije_reservation.global.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

// 요청 Body 크기 상한 (모든 경로). 로그인 없이 받는 신청(U3)도 JSON을 다 읽고 검증한 뒤에야 요청 제한을 세므로,
// 큰 Body를 계속 보내 메모리·CPU를 쓰게 하는 것을 읽기 전에 막는다
// 가장 큰 정상 요청(신청: 성함·소속·직책·이메일·예약 사유 한글 + 슬롯 13개)도 4KB 안쪽이라 넉넉히 16KB
// - Content-Length가 상한을 넘으면 읽지 않고 바로 413 REQUEST_TOO_LARGE
// - 길이를 미리 알리지 않는 요청(chunked)은 읽는 중에 상한을 넘으면 끊는다 → 본문을 읽지 못해 400 INVALID_FORMAT
// /api만 보지 않는다: "/api;x/…", "/%61pi/…"처럼 쓴 주소도 컨트롤러에는 닿는데 문자열 비교로는 빠져서. 화면 파일은 Body를 받지 않는다
// 보안 헤더(SecurityHeadersFilter) 바로 뒤, 다른 필터가 Body를 읽기 전에 돈다 (413 응답에도 보안 헤더가 붙게)
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    static final int MAX_BODY_BYTES = 16 * 1024;

    private static final ErrorCode ERROR = ErrorCode.REQUEST_TOO_LARGE;
    private static final byte[] ERROR_BODY = ("{\"status\":" + ERROR.getStatus().value() + ",\"code\":\"" + ERROR.getCode()
            + "\",\"message\":\"" + ERROR.getMessage() + "\"}").getBytes(StandardCharsets.UTF_8);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            response.setStatus(ERROR.getStatus().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getOutputStream().write(ERROR_BODY);
            return;
        }
        chain.doFilter(new LimitedBodyRequest(request), response);
    }

    // 읽은 바이트를 세다가 상한을 넘으면 IOException (Content-Length 없이 보낸 요청용)
    private static final class LimitedBodyRequest extends HttpServletRequestWrapper {

        private ServletInputStream limited;

        LimitedBodyRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (limited == null) {
                limited = new LimitedInputStream(super.getInputStream());
            }
            return limited;
        }
    }

    private static final class LimitedInputStream extends ServletInputStream {

        private final ServletInputStream delegate;
        private long read;

        LimitedInputStream(ServletInputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public int read() throws IOException {
            int b = delegate.read();
            if (b != -1) {
                count(1);
            }
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int n = delegate.read(buffer, offset, length);
            if (n > 0) {
                count(n);
            }
            return n;
        }

        private void count(int n) throws IOException {
            read += n;
            if (read > MAX_BODY_BYTES) {
                throw new IOException("요청 Body가 " + MAX_BODY_BYTES + "바이트를 넘습니다");
            }
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener listener) {
            delegate.setReadListener(listener);
        }
    }
}
