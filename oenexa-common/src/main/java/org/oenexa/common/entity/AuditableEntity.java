package org.oenexa.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Base auditable entity complying with OENEXA Enterprise Database Standards:
 * - Audit columns: created_at, updated_at, created_by, updated_by
 * - Optimistic locking: version
 * - Soft delete: deleted_at, deleted_by
 */
@Getter
@Setter
@MappedSuperclass
public abstract class AuditableEntity extends BaseEntity {

    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    /**
     * Optimistic locking counter to prevent lost updates across concurrent transactions.
     */
    @Version
    @Column(name = "version")
    private Long version = 0L;

    /**
     * Soft delete timestamp. Null means active record.
     */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /**
     * User or actor who executed the soft deletion.
     */
    @Column(name = "deleted_by")
    private String deletedBy;

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void softDelete(String actor) {
        this.deletedAt = LocalDateTime.now();
        this.deletedBy = actor;
    }

    public void restore() {
        this.deletedAt = null;
        this.deletedBy = null;
    }
}
