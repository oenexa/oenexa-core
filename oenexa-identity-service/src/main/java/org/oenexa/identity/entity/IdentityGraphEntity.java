package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "identity_graph_edges", indexes = {
        @Index(name = "idx_edge_id", columnList = "edge_id", unique = true),
        @Index(name = "idx_edge_source", columnList = "source_customer_id"),
        @Index(name = "idx_edge_target", columnList = "target_customer_id")
})
@Getter
@Setter
@NoArgsConstructor
public class IdentityGraphEntity extends AuditableEntity {

    @Column(name = "edge_id", nullable = false, unique = true, length = 64)
    private String edgeId;

    @Column(name = "source_customer_id", nullable = false, length = 64)
    private String sourceCustomerId;

    @Column(name = "target_customer_id", nullable = false, length = 64)
    private String targetCustomerId;

    @Column(name = "relation_type", nullable = false, length = 64)
    private String relationType;

    @Column(name = "confidence_score", nullable = false)
    private int confidenceScore = 100;
}
