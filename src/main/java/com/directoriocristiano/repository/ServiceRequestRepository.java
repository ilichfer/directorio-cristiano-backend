package com.directoriocristiano.repository;

import com.directoriocristiano.model.entity.ServiceRequest;
import com.directoriocristiano.model.enums.ServiceRequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, UUID> {

    @EntityGraph(attributePaths = "business")
    List<ServiceRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);

    @EntityGraph(attributePaths = "business")
    List<ServiceRequest> findByBusinessIdOrderByCreatedAtDesc(UUID businessId);

    @EntityGraph(attributePaths = "business")
    List<ServiceRequest> findByBusinessIdAndStatusOrderByCreatedAtDesc(UUID businessId, ServiceRequestStatus status);

    Optional<ServiceRequest> findFirstByBusinessIdAndRequesterIdAndStatus(
            UUID businessId, UUID requesterId, ServiceRequestStatus status);

    /** Solicitudes nuevas por tienda, en una sola consulta para el panel del dueño (R7). */
    @Query("""
            SELECT r.business.id AS businessId, COUNT(r) AS total
            FROM ServiceRequest r
            WHERE r.business.id IN :businessIds AND r.status = :status
            GROUP BY r.business.id
            """)
    List<CountByBusiness> countByBusinessAndStatus(@Param("businessIds") Collection<UUID> businessIds,
                                                   @Param("status") ServiceRequestStatus status);

    interface CountByBusiness {
        UUID getBusinessId();
        long getTotal();
    }
}
