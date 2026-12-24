# oenexa-api-gateway — Request entry point

**Module type** Java service

## Responsibility

Hosts the platform's API gateway and adds regional metadata to requests and responses.

## How it works

1. `ApiGatewayApplication` starts the Spring Boot application.
2. `RegionMetadataFilter` reads the configured region and region role when the component is constructed.
3. For each request, the filter adds the region headers to the request and response, then passes the modified exchange to the remaining gateway chain.

## Dependencies and behavior

The filter uses Spring Cloud Gateway's reactive filter chain. The metadata describes the gateway's configured region. This page covers the application entry point and region metadata flow.

## Code references

- [ApiGatewayApplication.java](../../oenexa-api-gateway/src/main/java/org/oenexa/gateway/ApiGatewayApplication.java)
- [RegionMetadataFilter.java](../../oenexa-api-gateway/src/main/java/org/oenexa/gateway/filter/RegionMetadataFilter.java)

[Module index](README.md)
