package com.directoriocristiano.model.entity;

import com.directoriocristiano.model.enums.ServiceRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pedido de un cliente a una tienda (specs/003). Guarda copia de los datos del cliente y de los
 * nombres de servicio al enviarse (FR-009), para que no cambien si después se editan.
 */
@Entity
@Table(name = "service_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @Convert(converter = ServiceRequestStatus.DbConverter.class)
    @Column(nullable = false, length = 20)
    private ServiceRequestStatus status;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> services = new ArrayList<>();

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "preferred_date")
    private LocalDate preferredDate;

    @Column(name = "requester_name", nullable = false, length = 100)
    private String requesterName;

    @Column(name = "requester_phone", nullable = false, length = 30)
    private String requesterPhone;

    @Column(name = "requester_zone", nullable = false, length = 100)
    private String requesterZone;

    @Column(name = "requester_address", columnDefinition = "TEXT")
    private String requesterAddress;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    /** Bloqueo optimista: cliente y dueño pueden cambiarla a la vez (FR-015). */
    @Version
    @Column(nullable = false)
    private int version;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
