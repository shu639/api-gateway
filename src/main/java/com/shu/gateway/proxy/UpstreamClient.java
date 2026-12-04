package com.shu.gateway.proxy;

import java.util.concurrent.CompletableFuture;

public interface UpstreamClient {

    CompletableFuture<ProxyResponse> forward(ProxyRequest request);
}
