package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Primary
@Profile("test")
public class SimulatedRpcClientProvider implements RpcClientProvider {

    private static final String BTC_BLOCK_HASH = "00000000000000000001a2b3c4d5e6f700000000000000000001a2b3c4d5e6f7";
    private static final String BTC_TX_ID = "1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";
    private static final String EVM_BLOCK_HASH = "0x" + "a".repeat(64);
    private static final String EVM_NATIVE_TX = "0x" + "b".repeat(64);
    private static final String EVM_ERC20_TX = "0x" + "c".repeat(64);
    private static final String EVM_SENDER_1 = "0x" + "1".repeat(40);
    private static final String EVM_SENDER_2 = "0x" + "2".repeat(40);
    private static final String EVM_DEST = "0x" + "3".repeat(40);
    private static final String EVM_USDT = "0xdac17f958d2ee523a2206206994597c13d831ec7";
    private static final String TRANSFER_TOPIC = "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";
    private static final String SOL_BLOCK_HASH = "1".repeat(44);
    private static final String SOL_SIGNATURE = "2".repeat(87);
    private static final String SOL_SENDER = "3".repeat(44);
    private static final String SOL_DEST = "4".repeat(44);
    private static final String TRON_BLOCK_HASH = "d".repeat(64);
    private static final String TRON_TX_ID = "e".repeat(64);
    private static final String TRON_SENDER = "41" + "1".repeat(40);
    private static final String TRON_DEST = "T" + "2".repeat(33);

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, JsonNode> responses = new HashMap<>();

    public SimulatedRpcClientProvider() {
        initDefaultFixtures();
    }

    public void setResponse(String key, String json) {
        try {
            responses.put(key, mapper.readTree(json));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void initDefaultFixtures() {
        // OENEXA onxc_blockHeight
        setResponse("onxc_blockHeight", "{\"result\": 10500}");
        // OENEXA onxc_blockByHeight
        setResponse("onxc_blockByHeight", """
            {
              "result": {
                "hash": "1111111111111111111111111111111111111111111111111111111111111111",
                "height": 10500,
                "tx_count": 1,
                "transactions": [
                  {
                    "type": 1,
                    "hash": "0x2222222222222222222222222222222222222222222222222222222222222222",
                    "from": "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                    "to": "0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                    "amount": 25000000000
                  }
                ]
              }
            }
        """);
        // Bitcoin getblockcount
        setResponse("getblockcount", "{\"result\": 840005}");
        // Bitcoin getblockhash
        setResponse("getblockhash", "{\"result\": \"" + BTC_BLOCK_HASH + "\"}");
        // Bitcoin getblock
        setResponse("getblock", """
            {
              "result": {
                "height": 840005,
                "hash": "%s",
                "nTx": 1,
                "tx": [
                  {
                    "txid": "%s",
                    "vout": [
                      {
                        "n": 0,
                        "value": 1.50000000,
                        "scriptPubKey": {
                          "address": "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh"
                        }
                      }
                    ]
                  }
                ]
              }
            }
        """.formatted(BTC_BLOCK_HASH, BTC_TX_ID));

        // EVM eth_blockNumber
        setResponse("eth_blockNumber", "{\"result\": \"0x1312d00\"}"); // 20000000
        // EVM eth_getBlockByNumber
        setResponse("eth_getBlockByNumber", """
            {
              "result": {
                "number": "0x1312d00",
                "hash": "%s",
                "transactions": [
                  {
                    "hash": "%s",
                    "from": "%s",
                    "to": "%s",
                    "value": "0xde0b6b3a7640000",
                    "input": "0x"
                  },
                  {
                    "hash": "%s",
                    "from": "%s",
                    "to": "%s",
                    "value": "0x0",
                    "input": "0xa9059cbb000000000000000000000000%s0000000000000000000000000000000000000000000000000000000005f5e100"
                  }
                ]
              }
            }
        """.formatted(EVM_BLOCK_HASH, EVM_NATIVE_TX, EVM_SENDER_1, EVM_DEST, EVM_ERC20_TX, EVM_SENDER_2, EVM_USDT, EVM_DEST.substring(2)));

        setResponse("eth_getTransactionReceipt:" + EVM_NATIVE_TX, """
            {
              "result": {
                "transactionHash": "%s",
                "blockHash": "%s",
                "blockNumber": "0x1312d00",
                "status": "0x1",
                "logs": []
              }
            }
        """.formatted(EVM_NATIVE_TX, EVM_BLOCK_HASH));

        setResponse("eth_getTransactionReceipt:" + EVM_ERC20_TX, """
            {
              "result": {
                "transactionHash": "%s",
                "blockHash": "%s",
                "blockNumber": "0x1312d00",
                "status": "0x1",
                "logs": [
                  {
                    "address": "%s",
                    "topics": [
                      "%s",
                      "0x000000000000000000000000%s",
                      "0x000000000000000000000000%s"
                    ],
                    "data": "0x0000000000000000000000000000000000000000000000000000000005f5e100"
                  }
                ]
              }
            }
        """.formatted(EVM_ERC20_TX, EVM_BLOCK_HASH, EVM_USDT, TRANSFER_TOPIC, EVM_SENDER_2.substring(2), EVM_DEST.substring(2)));

        // Solana getSlot
        setResponse("getSlot", "{\"result\": 270000050}");
        // Solana getBlock
        setResponse("getBlock", """
            {
              "result": {
                "blockhash": "%s",
                "transactions": [
                  {
                    "meta": { "err": null },
                    "transaction": {
                      "signatures": ["%s"],
                      "message": {
                        "instructions": [
                          {
                            "program": "system",
                            "parsed": {
                              "type": "transfer",
                              "info": {
                                "source": "%s",
                                "destination": "%s",
                                "lamports": 5000000000
                              }
                            }
                          }
                        ]
                      }
                    }
                  }
                ]
              }
            }
        """.formatted(SOL_BLOCK_HASH, SOL_SIGNATURE, SOL_SENDER, SOL_DEST));
    }

    @Override
    public JsonNode executeJsonRpc(String rpcUrl, String method, Object params) {
        if (params instanceof List<?> list && !list.isEmpty()) {
            String keyed = method + ":" + list.getFirst();
            if (responses.containsKey(keyed)) {
                return responses.get(keyed);
            }
        }
        if (responses.containsKey(method)) {
            return responses.get(method);
        }
        return null;
    }

    @Override
    public String executeHttpGet(String url) {
        if (url != null && url.contains("getnowblock")) {
            return """
                {
                  "block_header": {
                    "raw_data": {
                      "number": 62000010
                    }
                  }
                }
            """;
        }
        if (url != null && url.contains("getblockbynum")) {
            return """
                {
                  "blockID": "%s",
                  "block_header": {
                    "raw_data": {
                      "number": 62000010
                    }
                  },
                  "transactions": [
                    {
                      "txID": "%s",
                      "ret": [{ "contractRet": "SUCCESS" }],
                      "raw_data": {
                        "contract": [
                          {
                            "type": "TransferContract",
                            "parameter": {
                              "value": {
                                "owner_address": "%s",
                                "to_address": "%s",
                                "amount": 100000000
                              }
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.formatted(TRON_BLOCK_HASH, TRON_TX_ID, TRON_SENDER, TRON_DEST);
        }
        return null;
    }
}
