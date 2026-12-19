package com.revo.support;

import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpHeaders;
import java.util.List;
import java.util.Map;

public record ApiResult(int status, String body, HttpHeaders headers) {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /** Walks the JSON body by a dotted path, for example "data.user.id" or "data.content.0.title". */
    public Object at(String path) {
        Object current = MAPPER.readValue(body, Object.class);
        for (String segment : path.split("\\.")) {
            if (current instanceof Map<?, ?> map) {
                current = map.get(segment);
            } else if (current instanceof List<?> list) {
                current = list.get(Integer.parseInt(segment));
            } else {
                return null;
            }
        }
        return current;
    }

    public String str(String path) {
        Object value = at(path);
        return value == null ? null : String.valueOf(value);
    }

    /** Returns "name=value" of a cookie set by this response, ready to send back, or null. */
    public String cookie(String name) {
        return headers.allValues("set-cookie").stream()
                .filter(c -> c.startsWith(name + "="))
                .map(c -> c.contains(";") ? c.substring(0, c.indexOf(';')) : c)
                .findFirst()
                .orElse(null);
    }
}