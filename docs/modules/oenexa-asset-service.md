# oenexa-asset-service — Asset catalog

**Module type** Java service

## Responsibility

Maintains the catalog of assets, networks, fee schedules and availability statuses.

## How it works

1. On initialization, AssetServiceImpl seeds defaults when the asset repository is empty.
2. createAsset normalizes the symbol, checks for an existing asset, builds and saves the entity, then publishes an asset-created event.
3. Network and fee operations use helper classes to prepare records, persist them and publish changes. Query methods delegate to catalog and mapping helpers.

## Dependencies and behavior

Uses asset, network, fee and contract repositories and an event publisher. Catalog status fields describe stored configuration.

## Code references

- [AssetServiceImpl.java](../../oenexa-asset-service/src/main/java/org/oenexa/asset/service/AssetServiceImpl.java)
- [AssetController.java](../../oenexa-asset-service/src/main/java/org/oenexa/asset/controller/AssetController.java)

[Module index](README.md)

