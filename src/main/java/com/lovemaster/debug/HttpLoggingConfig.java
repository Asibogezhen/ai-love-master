package com.lovemaster.debug;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.StreamUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Configuration
public class HttpLoggingConfig {

    @Bean
    public RestClientCustomizer loggingRestClientCustomizer() {
        Logger log = LoggerFactory.getLogger("HTTP-REQ");
        return builder -> builder.requestInterceptor(
                (HttpRequest request, byte[] body, ClientHttpRequestExecution execution) -> {
                    String bodyStr = new String(body, StandardCharsets.UTF_8);
                    boolean hasTools = bodyStr.contains("\"tools\"");
                    log.info(">>> {} {} | hasTools={} | bodyLen={}",
                            request.getMethod(), request.getURI(),
                            hasTools, bodyStr.length());
                    if (hasTools) {
                        log.info(">>> BODY: {}", bodyStr.length() > 3000
                                ? bodyStr.substring(0, 3000) + "..." : bodyStr);
                    }

                    ClientHttpResponse resp = execution.execute(request, body);
                    byte[] respBytes = StreamUtils.copyToByteArray(resp.getBody());
                    String respStr = new String(respBytes, StandardCharsets.UTF_8);
                    boolean hasToolCalls = respStr.contains("tool_calls");
                    if (hasToolCalls) {
                        log.info("<<< HAS TOOL CALLS: {}",
                                respStr.substring(0, Math.min(800, respStr.length())));
                    }

                    // 包装响应，替换已被消费的 body stream
                    ClientHttpResponse wrapped = new ClientHttpResponse() {
                        @Override
                        public InputStream getBody() {
                            return new ByteArrayInputStream(respBytes);
                        }
                        @Override
                        public HttpStatusCode getStatusCode() throws IOException {
                            return resp.getStatusCode();
                        }
                        @Override
                        public String getStatusText() throws IOException {
                            return resp.getStatusText();
                        }
                        @Override
                        public void close() {
                            resp.close();
                        }
                        @Override
                        public org.springframework.http.HttpHeaders getHeaders() {
                            return resp.getHeaders();
                        }
                    };
                    return wrapped;
                });
    }
}
