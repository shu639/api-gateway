package com.shu.gateway.router;

public enum RouteMethod {

    GET,
    POST,
    PUT,
    PATCH,
    DELETE,
    HEAD,
    OPTIONS,
    ALL;

    public boolean matches(String requestMethod) {
        return this == ALL || name().equalsIgnoreCase(requestMethod);
    }
}
