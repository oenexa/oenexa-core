package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name="permissions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String resource;
    private String action;
    private String description;
}
