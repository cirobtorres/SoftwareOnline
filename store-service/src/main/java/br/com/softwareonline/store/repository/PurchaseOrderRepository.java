package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.PurchaseOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID>, JpaSpecificationExecutor<PurchaseOrder> {

    Optional<PurchaseOrder> findByCartId(UUID cartId);

    @Query("""
            select o from PurchaseOrder o
            left join fetch o.items
            where o.publicToken = :publicToken
            """)
    Optional<PurchaseOrder> findWithItemsByPublicToken(@Param("publicToken") UUID publicToken);

    @Query("""
            select o from PurchaseOrder o
            left join fetch o.items
            where o.id = :id
            """)
    Optional<PurchaseOrder> findWithItemsById(@Param("id") UUID id);

    /** Pedidos pagos esperando chave, na ordem do pagamento (atendidos nessa ordem). */
    @Query("""
            select o.id from PurchaseOrder o
            where o.status = br.com.softwareonline.store.domain.OrderStatus.AWAITING_STOCK
            order by o.paidAt, o.id
            """)
    java.util.List<UUID> findIdsAwaitingStock(org.springframework.data.domain.Pageable page);

    // Dois eventos do mesmo pedido chegando juntos são processados um por vez
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") UUID id);
}
