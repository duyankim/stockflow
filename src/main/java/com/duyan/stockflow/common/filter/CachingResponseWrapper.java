package com.duyan.stockflow.common.filter;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

import java.io.*;

/**
 * 응답 본문을 캡처하기 위한 래퍼 클래스
 * IdempotencyFilter에서 응답 내용을 Redis에 저장하기 위해 사용
 */
public class CachingResponseWrapper extends HttpServletResponseWrapper {

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final PrintWriter writer = new PrintWriter(new OutputStreamWriter(buffer));

    public CachingResponseWrapper(HttpServletResponse response) {
        super(response);
    }

    @Override
    public PrintWriter getWriter() {
        return writer;
    }

    @Override
    public ServletOutputStream getOutputStream() {
        return new ServletOutputStream() {
            @Override
            public boolean isReady() { return true; }

            @Override
            public void setWriteListener(WriteListener listener) {}

            @Override
            public void write(int b) {
                buffer.write(b);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                buffer.write(b, off, len);
            }
        };
    }

    public String getBody() {
        writer.flush();
        return buffer.toString();
    }

    /**
     * 캡처된 응답을 실제 응답 스트림으로 복사
     */
    public void copyBodyToResponse() throws IOException {
        writer.flush();
        byte[] body = buffer.toByteArray();
        getResponse().getOutputStream().write(body);
        getResponse().getOutputStream().flush();
    }
}
