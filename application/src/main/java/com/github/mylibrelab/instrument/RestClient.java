/*
 * Copyright (C) 2026 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab.instrument;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Full HTTP/REST client supporting GET, POST, PUT, PATCH, and DELETE with custom headers and
 * bounded timeouts via JDK 17 {@link HttpClient}.
 */
public final class RestClient {

    private final HttpClient http;

    public record Response(int statusCode, String body, Map<String, String> headers) {
        public Response {
            headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        }

        public boolean isSuccess() {
            return statusCode >= 200 && statusCode < 300;
        }
    }

    public RestClient() {
        this(Duration.ofSeconds(10));
    }

    public RestClient(final Duration connectTimeout) {
        this.http = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public Response get(final String url, final Map<String, String> headers, final int timeoutMs)
            throws IOException, InterruptedException {
        return request("GET", url, null, null, headers, timeoutMs);
    }

    public Response post(final String url, final String body, final String contentType,
            final Map<String, String> headers, final int timeoutMs) throws IOException, InterruptedException {
        return request("POST", url, body, contentType, headers, timeoutMs);
    }

    public Response put(final String url, final String body, final String contentType,
            final Map<String, String> headers, final int timeoutMs) throws IOException, InterruptedException {
        return request("PUT", url, body, contentType, headers, timeoutMs);
    }

    public Response delete(final String url, final Map<String, String> headers, final int timeoutMs)
            throws IOException, InterruptedException {
        return request("DELETE", url, null, null, headers, timeoutMs);
    }

    public Response request(final String method, final String url, final String body, final String contentType,
            final Map<String, String> headers, final int timeoutMs) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(Math.max(50, timeoutMs)));
        if (contentType != null && !contentType.isBlank()) {
            builder.header("Content-Type", contentType);
        }
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                builder.header(e.getKey(), e.getValue());
            }
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body);
        builder.method(method.toUpperCase(java.util.Locale.ROOT), publisher);

        HttpResponse<String> resp = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        Map<String, String> flatHeaders = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : resp.headers().map().entrySet()) {
            if (!e.getValue().isEmpty()) {
                flatHeaders.put(e.getKey(), String.join(", ", e.getValue()));
            }
        }
        return new Response(resp.statusCode(), resp.body(), flatHeaders);
    }
}
