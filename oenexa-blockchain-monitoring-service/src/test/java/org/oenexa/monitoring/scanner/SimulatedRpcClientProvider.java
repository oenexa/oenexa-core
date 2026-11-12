package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@Primary
@Profile("test")
public class SimulatedRpcClientProvider implements RpcClientProvider {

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
                "hash": "0xoenexablockhash1234567890abcdef1234567890abcdef1234567890abcdef",
                "height": 10500,
                "transactions": [
                  {
                    "hash": "0xoenexatxhash111122223333444455556666777788889999aaaabbbbccccddddeeee",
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
        setResponse("getblockhash", "{\"result\": \"00000000000000000001a2b3c4d5e6f7\"}");
        // Bitcoin getblock
        setResponse("getblock", """
            {
              "result": {
                "hash": "00000000000000000001a2b3c4d5e6f7",
                "tx": [
                  {
                    "txid": "btc-tx-123456",
                    "vout": [
                      {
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
        """);

        // EVM eth_blockNumber
        setResponse("eth_blockNumber", "{\"result\": \"0x1312d00\"}"); // 20000000
        // EVM eth_getBlockByNumber
        setResponse("eth_getBlockByNumber", """
            {
              "result": {
                "hash": "0xblockhashevm1234567890abcdef",
                "transactions": [
                  {
                    "hash": "0xevmtx123",
                    "from": "0xsender11111111111111111111111111111111",
                    "to": "0xusertestevmaddress1234567890abcdef1234",
                    "value": "0xde0b6b3a7640000",
                    "input": "0x"
                  },
                  {
                    "hash": "0xerc20tx456",
                    "from": "0xsender22222222222222222222222222222222",
                    "to": "0xdac17f958d2ee523a2206206994597c13d831ec7",
                    "value": "0x0",
                    "input": "0xa9059cbb000000000000000000000000usertestevmaddress1234567890abcdef12340000000000000000000000000000000000000000000000000000000005f5e100"
                  }
                ]
              }
            }
        """);

        // Solana getSlot
        setResponse("getSlot", "{\"result\": 270000050}");
        // Solana getBlock
        setResponse("getBlock", """
            {
              "result": {
                "blockhash": "solanablockhash1234567890abcdef",
                "transactions": [
                  {
                    "meta": { "err": null },
                    "transaction": {
                      "signatures": ["sol-signature-111111111"],
                      "message": {
                        "instructions": [
                          {
                            "program": "system",
                            "parsed": {
                              "type": "transfer",
                              "info": {
                                "source": "SenderSolAddress1111111111111111111",
                                "destination": "SolTestUserDestinationAddress11111111111",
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
        """);
    }

    @Override
    public JsonNode executeJsonRpc(String rpcUrl, String method, Object params) {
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
                  "blockID": "tronblockhash1234567890abcdef",
                  "transactions": [
                    {
                      "txID": "tron-tx-999888",
                      "raw_data": {
                        "contract": [
                          {
                            "type": "TransferContract",
                            "parameter": {
                              "value": {
                                "owner_address": "41senderaddress1111",
                                "to_address": "TTestUserTronAddress111111111111111",
                                "amount": 100000000
                              }
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """;
        }
        return null;
    }
}
