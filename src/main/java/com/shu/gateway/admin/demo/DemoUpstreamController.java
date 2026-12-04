package com.shu.gateway.admin.demo;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local demonstration upstream. It is intentionally not protected by the admin
 * token because it lives outside /admin/api.
 */
@RestController
@RequestMapping("/demo")
public class DemoUpstreamController {

    @RequestMapping(
            value = "/echo",
            method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT,
                    RequestMethod.PATCH, RequestMethod.DELETE, RequestMethod.OPTIONS,
                    RequestMethod.HEAD})
    public Map<String, Object> echo(HttpServletRequest request,
                                    @RequestBody(required = false) String body) {
        Map<String, String> headers = new TreeMap<>();
        Collections.list(request.getHeaderNames())
                .forEach(name -> headers.put(name, request.getHeader(name)));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("method", request.getMethod());
        result.put("path", request.getRequestURI());
        result.put("query", request.getQueryString());
        result.put("body", body);
        result.put("headers", headers);
        result.put("timestamp", Instant.now());
        return result;
    }

    @GetMapping("/delay/{ms}")
    public Map<String, Object> delay(@PathVariable long ms) throws InterruptedException {
        long capped = Math.min(Math.max(ms, 0), 10_000);
        Thread.sleep(capped);
        return Map.of("delayedMs", capped, "timestamp", Instant.now());
    }

    @GetMapping("/status/{code}")
    public ResponseEntity<Map<String, Object>> status(@PathVariable int code) {
        int status = Math.min(Math.max(code, 100), 599);
        return ResponseEntity.status(status)
                .body(Map.of("status", status, "timestamp", Instant.now()));
    }
}
