package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;

public interface RpcClientProvider {
    JsonNode executeJsonRpc(String rpcUrl, String method, Object params);
    String executeHttpGet(String url);
}
